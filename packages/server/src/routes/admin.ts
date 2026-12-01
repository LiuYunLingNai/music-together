import { Router, type NextFunction, type Request, type Response } from 'express'
import bcrypt from 'bcryptjs'
import * as z from 'zod/v4'
import { mkdir, rm, writeFile } from 'node:fs/promises'
import path from 'node:path'
import sharp from 'sharp'
import type { TypedServer } from '../middleware/types.js'
import { roomRepo } from '../repositories/roomRepository.js'
import { userRepo } from '../repositories/userRepository.js'
import { audioProxyPolicyRepo } from '../repositories/audioProxyPolicyRepository.js'
import { backupSettingsRepo } from '../repositories/backupSettingsRepository.js'
import { globalBackgroundRepo } from '../repositories/globalBackgroundRepository.js'
import { platformAuthRepo } from '../repositories/platformAuthRepository.js'
import { databasePath } from '../repositories/database.js'
import { config } from '../config.js'
import { destroyRoom } from '../services/roomLifecycleService.js'
import {
  createManualBackup,
  deleteBackup,
  isBackupRunning,
  listBackups,
  refreshBackupScheduler,
} from '../services/backupService.js'
import { kickUserFromRoom, refreshAccountMembership } from '../services/roomService.js'
import { estimateCurrentTime } from '../services/syncService.js'
import { getStreamResolutionMetrics } from '../services/streamResolutionService.js'
import { getTtmlProxyMetrics } from '../services/ttmlProxyService.js'
import { getAmllLyricsMetrics } from '../services/amllLyricsService.js'
import { getPlaybackMetrics } from '../services/playbackMetrics.js'
import * as authService from '../services/authService.js'
import {
  deleteBackgroundLibraryItem,
  importBackgroundToLibrary,
  isMatchingBackgroundUrl,
  listBackgroundLibrary,
  resolveBackgroundLibraryItem,
} from '../services/backgroundLibraryService.js'
import { logger } from '../utils/logger.js'
import {
  EVENTS,
  backgroundLibrarySelectSchema,
  backgroundLibraryUploadSchema,
  globalBackgroundPatchSchema,
  musicSourceSchema,
} from '@music-together/shared'

function auditContext(req: Request): Record<string, unknown> {
  return {
    operatorId: req.identityUserId ?? null,
    requestIp: req.ip,
    method: req.method,
    path: req.originalUrl,
  }
}

function requireServerAdmin(req: Request, res: Response, next: NextFunction): void {
  if (!req.identityUserId || !userRepo.isServerAdmin(req.identityUserId)) {
    logger.warn('非服务器管理员尝试访问管理接口', {
      event: 'admin.access_denied',
      ...auditContext(req),
    })
    res.status(403).json({ error: 'Forbidden' })
    return
  }
  next()
}

const resetPasswordSchema = z.object({
  password: z.string().min(8, '密码至少需要 8 个字符').max(128),
})

const audioProxyPolicyPatchSchema = z.object({
  kugouForceProxy: z.boolean(),
})

const backupSettingsPatchSchema = z
  .object({
    enabled: z.boolean().optional(),
    cleanupEnabled: z.boolean().optional(),
    intervalHours: z.number().int().min(1).max(24 * 365).optional(),
    retentionDays: z.number().int().min(1).max(3650).optional(),
  })
  .refine(
    (value) =>
      value.enabled !== undefined ||
      value.cleanupEnabled !== undefined ||
      value.intervalHours !== undefined ||
      value.retentionDays !== undefined,
    { message: 'No backup setting was provided' },
  )

const backgroundSourceSchema = z
  .object({
    image: z.string().min(1).optional(),
    imageUrl: z.string().url().optional(),
  })
  .refine((value) => Boolean(value.image) !== Boolean(value.imageUrl), {
    message: 'Provide either an image upload or an image URL',
  })
const backgroundPatchSchema = globalBackgroundPatchSchema
const MAX_BACKGROUND_BYTES = 6 * 1024 * 1024

export function createAdminRoutes(io: TypedServer): Router {
  const router = Router()
  router.use(requireServerAdmin)

  // -------------------------------------------------------------------------
  // 概览：一次请求聚合版本/用户/房间信息，减少前端多次往返
  // -------------------------------------------------------------------------
  router.get('/overview', (req, res) => {
    const users = userRepo.list()
    const rooms = Array.from(roomRepo.getAll().values())
    logger.info('服务器管理员查看了系统概览', {
      event: 'admin.overview_viewed',
      ...auditContext(req),
      userCount: users.length,
      roomCount: rooms.length,
    })
    res.json({
      version: config.version,
      healthy: true,
      streamResolution: getStreamResolutionMetrics(),
      playback: getPlaybackMetrics(),
      lyrics: {
        ttmlProxy: getTtmlProxyMetrics(),
        amll: getAmllLyricsMetrics(),
      },
      users: users.map((user) => ({
        id: user.id,
        nickname: user.nickname,
        avatarUrl: user.avatarUrl,
        role: user.role,
        hasPassword: Boolean(user.passwordHash),
        createdAt: user.createdAt,
        updatedAt: user.updatedAt,
        lastSeenAt: user.lastSeenAt,
      })),
      rooms: rooms.map((room) => ({
        id: room.id,
        name: room.name,
        creatorId: room.creatorId,
        userCount: room.users.length,
        hasPassword: room.password !== null,
        hidden: room.hidden,
        permanent: room.permanent,
        currentTrackTitle: room.currentTrack?.title ?? null,
      })),
    })
  })

  router.get('/audio-proxy-policy', (req, res) => {
    const policy = audioProxyPolicyRepo.get()
    logger.info('服务器管理员查看了音频代理策略', {
      event: 'admin.audio_proxy_policy_viewed',
      ...auditContext(req),
    })
    res.json(policy)
  })

  router.patch('/audio-proxy-policy', (req, res) => {
    const parsed = audioProxyPolicyPatchSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid audio proxy policy' })
      return
    }
    const policy = audioProxyPolicyRepo.update(parsed.data)
    io.to('lobby').emit(EVENTS.SERVER_AUDIO_PROXY_POLICY, policy)
    logger.info('服务器管理员更新了音频代理策略', {
      event: 'admin.audio_proxy_policy_updated',
      ...auditContext(req),
      ...policy,
    })
    res.json(policy)
  })

  router.get('/backup-settings', (req, res) => {
    const settings = backupSettingsRepo.get()
    logger.info('服务器管理员查看了备份设置', {
      event: 'admin.backup_settings_viewed',
      ...auditContext(req),
    })
    res.json(settings)
  })

  router.patch('/backup-settings', (req, res) => {
    const parsed = backupSettingsPatchSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid backup settings' })
      return
    }

    const previous = backupSettingsRepo.get()
    const settings = backupSettingsRepo.update(parsed.data)
    refreshBackupScheduler(!previous.enabled && settings.enabled)
    logger.info('服务器管理员更新了备份设置', {
      event: 'admin.backup_settings_updated',
      ...auditContext(req),
      ...settings,
    })
    res.json(settings)
  })

  router.get('/background', (req, res) => {
    const settings = globalBackgroundRepo.get()
    logger.info('服务器管理员查看了全局背景设置', {
      event: 'admin.global_background_viewed',
      ...auditContext(req),
      hasBackground: Boolean(settings.backgroundUrl),
    })
    res.json(settings)
  })

  router.post('/background', async (req, res) => {
    const parsed = backgroundSourceSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid image' })
      return
    }

    try {
      if (parsed.data.imageUrl) {
        const parsedUrl = new URL(parsed.data.imageUrl)
        if (!['http:', 'https:'].includes(parsedUrl.protocol)) {
          res.status(400).json({ error: 'Only HTTP and HTTPS image URLs are supported' })
          return
        }
        const settings = globalBackgroundRepo.update({ backgroundUrl: parsed.data.imageUrl })
        io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
        res.json(settings)
        return
      }

      const match = /^data:image\/(png|jpeg|jpg|webp);base64,([a-z0-9+/=]+)$/i.exec(parsed.data.image!)
      if (!match) throw new Error('Only PNG, JPEG, and WebP images are supported')
      const input = Buffer.from(match[2]!, 'base64')
      if (input.length > MAX_BACKGROUND_BYTES) throw new Error('Background image must be 6MB or smaller')

      const output = await sharp(input, { failOn: 'error' })
        .rotate()
        .resize(2560, 1440, { fit: 'inside', withoutEnlargement: true })
        .webp({ quality: 84 })
        .toBuffer()
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      await mkdir(backgroundsDir, { recursive: true })
      await writeFile(path.join(backgroundsDir, 'global-background.webp'), output)
      const settings = globalBackgroundRepo.update({
        backgroundUrl: `/uploads/backgrounds/global-background.webp?v=${Date.now()}`,
      })
      io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
      logger.info('服务器管理员更新了全局背景', {
        event: 'admin.global_background_updated',
        ...auditContext(req),
        inputBytes: input.length,
        outputBytes: output.length,
      })
      res.json(settings)
    } catch (err) {
      logger.warn('Global background processing failed', { err, ...auditContext(req) })
      res.status(400).json({ error: 'Invalid image data' })
    }
  })

  router.patch('/background', (req, res) => {
    const parsed = backgroundPatchSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid background settings' })
      return
    }
    const settings = globalBackgroundRepo.update(parsed.data)
    io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
    res.json(settings)
  })

  router.delete('/background', async (req, res) => {
    try {
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      await rm(path.join(backgroundsDir, 'global-background.webp'), { force: true })
      const settings = globalBackgroundRepo.update({ backgroundUrl: null })
      io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
      logger.info('服务器管理员移除了全局背景', {
        event: 'admin.global_background_removed',
        ...auditContext(req),
      })
      res.json(settings)
    } catch (err) {
      logger.error('Global background removal failed', err, auditContext(req))
      res.status(500).json({ error: 'Failed to remove background' })
    }
  })

  router.get('/background/library', async (req, res) => {
    try {
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      const library = await listBackgroundLibrary(backgroundsDir)
      res.json(library)
    } catch (err) {
      logger.error('Failed to list background library', err, auditContext(req))
      res.status(500).json({ error: 'Failed to list background library' })
    }
  })

  router.post('/background/library', async (req, res) => {
    const parsed = backgroundLibraryUploadSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid image payload' })
      return
    }
    try {
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      const item = await importBackgroundToLibrary(backgroundsDir, parsed.data)
      logger.info('服务器管理员导入了壁纸到背景库', {
        event: 'admin.background_library_imported',
        ...auditContext(req),
        itemId: item.id,
        bytes: item.size,
      })
      res.status(201).json(item)
    } catch (err) {
      logger.warn('Background library import failed', { err, ...auditContext(req) })
      res.status(400).json({ error: err instanceof Error ? err.message : 'Invalid image data' })
    }
  })

  router.post('/background/library/select', async (req, res) => {
    const parsed = backgroundLibrarySelectSchema.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid background item id' })
      return
    }
    try {
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      const resolved = await resolveBackgroundLibraryItem(backgroundsDir, parsed.data.id)
      if (!resolved) {
        res.status(404).json({ error: '背景图片不存在或已移除' })
        return
      }
      const settings = globalBackgroundRepo.update({ backgroundUrl: resolved.item.url })
      io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
      logger.info('服务器管理员从壁纸库切换了全局背景', {
        event: 'admin.background_library_selected',
        ...auditContext(req),
        itemId: resolved.item.id,
      })
      res.json(settings)
    } catch (err) {
      logger.error('Failed to select background library item', err, auditContext(req))
      res.status(500).json({ error: 'Failed to apply background image' })
    }
  })

  router.delete('/background/library/:id', async (req, res) => {
    try {
      const id = req.params.id
      const backgroundsDir = path.join(path.dirname(databasePath), 'backgrounds')
      const removed = await deleteBackgroundLibraryItem(backgroundsDir, id)
      if (!removed) {
        res.status(404).json({ error: '背景图片不存在' })
        return
      }
      const current = globalBackgroundRepo.get()
      let settings = current
      if (isMatchingBackgroundUrl(current.backgroundUrl, removed.url)) {
        settings = globalBackgroundRepo.update({ backgroundUrl: null })
        io.emit(EVENTS.SERVER_GLOBAL_BACKGROUND, settings)
      }
      logger.info('服务器管理员删除了壁纸库图片', {
        event: 'admin.background_library_deleted',
        ...auditContext(req),
        itemId: removed.id,
      })
      res.json({ deletedId: removed.id, settings })
    } catch (err) {
      logger.error('Failed to delete background library item', err, auditContext(req))
      res.status(500).json({ error: 'Failed to delete background image' })
    }
  })

  router.get('/users', (req, res) => {
    const users = userRepo.list()
    logger.info('服务器管理员查看了账号列表', {
      event: 'admin.users_viewed',
      ...auditContext(req),
      resultCount: users.length,
    })
    res.json({
      users: users.map((user) => ({
        id: user.id,
        nickname: user.nickname,
        avatarUrl: user.avatarUrl,
        role: user.role,
        hasPassword: Boolean(user.passwordHash),
        createdAt: user.createdAt,
        updatedAt: user.updatedAt,
        lastSeenAt: user.lastSeenAt,
      })),
    })
  })

  router.delete('/users/:userId', (req, res) => {
    if (req.params.userId === req.identityUserId) {
      logger.warn('服务器管理员删除账号操作被拒绝', {
        event: 'admin.user_delete_rejected',
        ...auditContext(req),
        targetUserId: req.params.userId,
        reason: 'self_delete',
      })
      res.status(400).json({ error: '不能删除当前登录的管理员账号' })
      return
    }
    const target = userRepo.get(req.params.userId)
    if (!target) {
      logger.warn('服务器管理员删除账号操作失败', {
        event: 'admin.user_delete_failed',
        ...auditContext(req),
        targetUserId: req.params.userId,
        reason: 'not_found',
      })
      res.status(404).json({ error: 'User not found' })
      return
    }
    // 数据库里的 platform_auth 会随外键级联删除，但房间内存池里的凭据不会。
    // 不撤销的话，被删账号的会员 Cookie 会继续被房间用来播放和下载，
    // 永久房间可以一直用下去。与「解除单个平台授权」保持同样的处理。
    const affectedRooms = new Set<string>()
    for (const platform of musicSourceSchema.options) {
      for (const roomId of authService.revokeUserAuthorization(target.id, platform)) {
        affectedRooms.add(roomId)
      }
    }
    userRepo.delete(target.id)
    for (const roomId of affectedRooms) {
      io.to(roomId).emit(EVENTS.AUTH_STATUS_UPDATE, authService.getAllPlatformStatus(roomId))
    }
    logger.info(`服务器管理员删除了账号 ${target.id}`, {
      event: 'admin.user_deleted',
      ...auditContext(req),
      targetUserId: target.id,
      targetNickname: target.nickname,
      targetRole: target.role,
      targetHadPassword: Boolean(target.passwordHash),
    })
    res.status(204).send()
  })

  router.post('/users/:userId/reset-password', async (req, res) => {
    const parsed = resetPasswordSchema.safeParse(req.body)
    if (!parsed.success) {
      logger.warn('服务器管理员重置账号密码操作被拒绝', {
        event: 'admin.user_password_reset_rejected',
        ...auditContext(req),
        targetUserId: req.params.userId,
        reason: 'invalid_password',
      })
      res.status(400).json({ error: parsed.error.issues[0]?.message ?? 'Invalid password' })
      return
    }
    const user = userRepo.get(req.params.userId)
    if (!user) {
      logger.warn('服务器管理员重置账号密码操作失败', {
        event: 'admin.user_password_reset_failed',
        ...auditContext(req),
        targetUserId: req.params.userId,
        reason: 'not_found',
      })
      res.status(404).json({ error: 'User not found' })
      return
    }

    userRepo.setPasswordHash(user.id, await bcrypt.hash(parsed.data.password, 12))
    refreshAccountMembership(user.id, io)
    logger.info(`服务器管理员重置了账号 ${user.id} 的密码`, {
      event: 'admin.user_password_reset',
      ...auditContext(req),
      targetUserId: user.id,
      targetNickname: user.nickname,
      targetRole: user.role,
    })
    res.status(204).send()
  })

  router.get('/rooms', (req, res) => {
    // Read the complete repository directly; the lobby projection intentionally filters hidden rooms.
    const rooms = Array.from(roomRepo.getAll().values())
    logger.info('服务器管理员查看了活跃房间列表', {
      event: 'admin.rooms_viewed',
      ...auditContext(req),
      resultCount: rooms.length,
    })
    res.json({
      rooms: rooms.map((room) => ({
        id: room.id,
        name: room.name,
        creatorId: room.creatorId,
        userCount: room.users.length,
        hasPassword: room.password !== null,
        hidden: room.hidden,
        permanent: room.permanent,
        currentTrackTitle: room.currentTrack?.title ?? null,
      })),
    })
  })

  router.post('/rooms/:roomId/dissolve', (req, res) => {
    const room = roomRepo.get(req.params.roomId)
    if (!room) {
      logger.warn('服务器管理员解散房间操作失败', {
        event: 'admin.room_dissolve_failed',
        ...auditContext(req),
        targetRoomId: req.params.roomId,
        reason: 'not_found',
      })
      res.status(404).json({ error: 'Room not found' })
      return
    }
    const roomAudit = {
      targetRoomId: room.id,
      targetRoomName: room.name,
      creatorId: room.creatorId,
      userCount: room.users.length,
      passwordProtected: room.password !== null,
    }
    destroyRoom(room.id, io)
    logger.info(`服务器管理员解散了房间 ${room.id}`, {
      event: 'admin.room_dissolved',
      ...auditContext(req),
      ...roomAudit,
    })
    res.status(204).send()
  })

  // -------------------------------------------------------------------------
  // 房间详情 / 移出成员（不含密码等敏感字段）
  // -------------------------------------------------------------------------
  router.get('/rooms/:roomId', (req, res) => {
    const room = roomRepo.get(req.params.roomId)
    if (!room) {
      res.status(404).json({ error: 'Room not found' })
      return
    }
    logger.info('服务器管理员查看了房间详情', {
      event: 'admin.room_detail_viewed',
      ...auditContext(req),
      targetRoomId: room.id,
    })
    res.json({
      id: room.id,
      name: room.name,
      creatorId: room.creatorId,
      hostId: room.hostId,
      hasPassword: room.password !== null,
      hidden: room.hidden,
      permanent: room.permanent,
      audioQuality: room.audioQuality,
      playMode: room.playMode,
      isPlaying: room.playState.isPlaying,
      currentTime: room.playState.isPlaying ? estimateCurrentTime(room.id) : room.playState.currentTime,
      currentTrack: room.currentTrack
        ? { id: room.currentTrack.id, title: room.currentTrack.title, artist: room.currentTrack.artist, source: room.currentTrack.source }
        : null,
      queue: room.queue.map((track) => ({ id: track.id, title: track.title, artist: track.artist, source: track.source })),
      members: room.members.map((member) => ({
        id: member.id,
        nickname: member.nickname,
        avatarUrl: member.avatarUrl,
        role: member.role,
        isOnline: member.isOnline,
        lastSeenAt: member.lastSeenAt ?? null,
      })),
    })
  })

  router.post('/rooms/:roomId/kick/:userId', (req, res) => {
    const result = kickUserFromRoom(req.params.roomId, req.params.userId, io)
    if (!result.kicked) {
      logger.warn('服务器管理员移出成员操作失败', {
        event: 'admin.room_kick_failed',
        ...auditContext(req),
        targetRoomId: req.params.roomId,
        targetUserId: req.params.userId,
        reason: 'not_found',
      })
      res.status(404).json({ error: 'Room or member not found' })
      return
    }
    logger.info(`服务器管理员将用户 ${req.params.userId} 移出房间 ${req.params.roomId}`, {
      event: 'admin.room_kicked',
      ...auditContext(req),
      targetRoomId: req.params.roomId,
      targetUserId: req.params.userId,
      targetNickname: result.nickname,
    })
    res.status(204).send()
  })

  // -------------------------------------------------------------------------
  // 备份文件管理（列表/手动备份/删除）
  // -------------------------------------------------------------------------
  router.get('/backups', async (req, res) => {
    try {
      const backups = await listBackups()
      logger.info('服务器管理员查看了备份列表', {
        event: 'admin.backups_viewed',
        ...auditContext(req),
        resultCount: backups.length,
      })
      res.json({ backups, running: isBackupRunning() })
    } catch (err) {
      logger.error('获取备份列表失败', err, auditContext(req))
      res.status(500).json({ error: '获取备份列表失败' })
    }
  })

  router.post('/backups/run', async (req, res) => {
    if (isBackupRunning()) {
      res.status(409).json({ error: '已有备份任务正在进行' })
      return
    }
    try {
      const name = await createManualBackup()
      logger.info('服务器管理员手动创建了备份', {
        event: 'admin.backup_created',
        ...auditContext(req),
        backupName: name,
      })
      res.json({ name })
    } catch (err) {
      logger.error('手动备份失败', err, auditContext(req))
      res.status(500).json({ error: '备份失败，请查看服务端日志' })
    }
  })

  router.delete('/backups/:name', async (req, res) => {
    try {
      const deleted = await deleteBackup(req.params.name)
      if (!deleted) {
        res.status(404).json({ error: '备份不存在' })
        return
      }
      logger.info('服务器管理员删除了备份', {
        event: 'admin.backup_deleted',
        ...auditContext(req),
        backupName: req.params.name,
      })
      res.status(204).send()
    } catch (err) {
      if (err instanceof Error && err.message === 'Invalid backup name') {
        res.status(400).json({ error: '非法的备份名称' })
        return
      }
      logger.error('删除备份失败', err, auditContext(req))
      res.status(500).json({ error: '删除备份失败' })
    }
  })

  // -------------------------------------------------------------------------
  // 用户音乐平台授权（仅返回元信息，绝不返回 cookie）
  // -------------------------------------------------------------------------
  router.get('/users/:userId/platform-auths', (req, res) => {
    const user = userRepo.get(req.params.userId)
    if (!user) {
      res.status(404).json({ error: 'User not found' })
      return
    }
    const auths = platformAuthRepo.loadUser(user.id).map((auth) => ({
      platform: auth.platform,
      nickname: auth.nickname,
      vipType: auth.vipType,
      vipLabel: auth.vipLabel ?? null,
      vipLevel: auth.vipLevel ?? null,
      avatarUrl: auth.avatarUrl ?? null,
      credentialRefreshAttemptedAt: auth.credentialRefreshAttemptedAt ?? null,
    }))
    logger.info('服务器管理员查看了用户平台授权列表', {
      event: 'admin.platform_auths_viewed',
      ...auditContext(req),
      targetUserId: user.id,
      resultCount: auths.length,
    })
    res.json({ auths })
  })

  router.delete('/users/:userId/platform-auths/:platform', (req, res) => {
    const parsed = musicSourceSchema.safeParse(req.params.platform)
    if (!parsed.success) {
      res.status(400).json({ error: 'Invalid platform' })
      return
    }
    const user = userRepo.get(req.params.userId)
    if (!user) {
      res.status(404).json({ error: 'User not found' })
      return
    }
    const removed = platformAuthRepo.remove(user.id, parsed.data)
    if (!removed) {
      res.status(404).json({ error: 'Platform auth not found' })
      return
    }

    // Also remove from in-memory room cookie pool and notify user's sockets
    const platform = parsed.data
    const affectedRooms = authService.revokeUserAuthorization(user.id, platform)
    for (const [roomId] of roomRepo.getAll()) {
      for (const socket of io.getSocketsInRoom(roomId)) {
        if (socket.data.identityUserId === user.id) {
          socket.emit(EVENTS.AUTH_MY_STATUS, authService.getUserAuthStatus(user.id, roomId))
        }
      }
      if (affectedRooms.includes(roomId)) {
        io.to(roomId).emit(EVENTS.AUTH_STATUS_UPDATE, authService.getAllPlatformStatus(roomId))
      }
    }

    logger.info('服务器管理员解除了用户平台授权', {
      event: 'admin.platform_auth_revoked',
      ...auditContext(req),
      targetUserId: user.id,
      platform,
    })
    res.status(204).send()
  })

  return router
}

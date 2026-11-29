import assert from 'node:assert/strict'
import { mkdtempSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import path from 'node:path'
import test, { after } from 'node:test'
import { ROOM_REACTION_TYPES, roomReactionSchema, type Track } from '@music-together/shared'

const testDataDir = mkdtempSync(path.join(tmpdir(), 'music-together-lobby-list-'))
process.env.DATABASE_URL = `file:${path.join(testDataDir, 'test.db')}`

const roomService = await import('../src/services/roomService.js')
const { db } = await import('../src/repositories/database.js')
const { roomRepo } = await import('../src/repositories/roomRepository.js')

after(() => {
  db.close()
  rmSync(testDataDir, { recursive: true, force: true })
})

function makeTrack(overrides: Partial<Track> = {}): Track {
  return {
    id: 'track-1',
    title: '晴天',
    artist: ['周杰伦'],
    album: '叶惠美',
    duration: 269,
    cover: 'https://p1.music.126.net/full-cover.jpg',
    source: 'netease',
    sourceId: '186016',
    urlId: '186016',
    ...overrides,
  }
}

test('getPublicLobbyList projects lightweight cover artwork with thumbnail fallback and excludes hidden rooms', () => {
  const { room: thumbRoom } = roomService.createRoom('s1', 'Owner1', 'Thumb Room', null, 'u1')
  const { room: fullCoverRoom } = roomService.createRoom('s2', 'Owner2', 'Full Cover Room', 'secret', 'u2')
  const { room: idleRoom } = roomService.createRoom('s3', 'Owner3', 'Idle Room', null, 'u3')
  const { room: hiddenRoom } = roomService.createRoom('s4', 'Owner4', 'Hidden Room', null, 'u4')

  thumbRoom.currentTrack = makeTrack({
    id: 't-thumb',
    cover: 'https://p1.music.126.net/full-1.jpg',
    thumbnailCover: 'https://p1.music.126.net/thumb-1.jpg',
  })
  fullCoverRoom.currentTrack = makeTrack({
    id: 't-full',
    title: '夜曲',
    cover: 'https://p1.music.126.net/full-2.jpg',
    thumbnailCover: undefined,
  })
  idleRoom.currentTrack = null
  hiddenRoom.hidden = true
  hiddenRoom.currentTrack = makeTrack({ id: 't-hidden' })

  try {
    const list = roomRepo.getPublicLobbyList()
    const byId = new Map(list.map((item) => [item.id, item]))

    assert.equal(byId.get(thumbRoom.id)?.currentTrackCover, 'https://p1.music.126.net/thumb-1.jpg')
    assert.equal(byId.get(fullCoverRoom.id)?.currentTrackCover, 'https://p1.music.126.net/full-2.jpg')
    assert.equal(byId.get(fullCoverRoom.id)?.hasPassword, true)
    assert.equal(byId.get(idleRoom.id)?.currentTrackCover, null)
    assert.equal(byId.get(idleRoom.id)?.currentTrackTitle, null)
    assert.equal(byId.has(hiddenRoom.id), false)
  } finally {
    roomRepo.delete(thumbRoom.id)
    roomRepo.delete(fullCoverRoom.id)
    roomRepo.delete(idleRoom.id)
    roomRepo.delete(hiddenRoom.id)
  }
})

test('roomReactionSchema accepts allowed reaction types and rejects unknown values', () => {
  for (const reaction of ROOM_REACTION_TYPES) {
    const parsed = roomReactionSchema.safeParse({ reaction })
    assert.equal(parsed.success, true)
  }
  assert.equal(roomReactionSchema.safeParse({ reaction: 'invalid' }).success, false)
  assert.equal(roomReactionSchema.safeParse({}).success, false)
})

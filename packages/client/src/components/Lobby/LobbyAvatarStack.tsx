import { memo, useState } from 'react'
import type { RoomMemberPreview } from '@music-together/shared'
import { SERVER_URL } from '@/lib/config'

const AVATAR_TONES = ['#d96f55', '#4f82d8', '#8e6ad8', '#3d9b84', '#c9883a', '#c95c8c']

function pickTone(name: string): string {
  let hash = 0
  for (let i = 0; i < name.length; i += 1) {
    hash = (hash * 31 + name.charCodeAt(i)) | 0
  }
  return AVATAR_TONES[Math.abs(hash) % AVATAR_TONES.length]!
}

function resolveAvatarUrl(raw?: string | null): string | null {
  const trimmed = raw?.trim()
  if (!trimmed) return null
  if (trimmed.startsWith('/uploads/') || trimmed.startsWith('/api/')) {
    return `${SERVER_URL}${trimmed}`
  }
  return trimmed
}

function AvatarDot({ member }: { member: RoomMemberPreview }) {
  const [imgFailed, setImgFailed] = useState(false)
  const src = imgFailed ? null : resolveAvatarUrl(member.avatarUrl)
  const initial = (member.nickname.trim().slice(0, 1) || '?').toUpperCase()

  return (
    <span
      className="hs-avatar-dot"
      style={{ backgroundColor: pickTone(member.nickname) }}
      title={member.nickname}
    >
      {src ? (
        <img
          src={src}
          alt=""
          width={20}
          height={20}
          loading="lazy"
          decoding="async"
          referrerPolicy="no-referrer"
          onError={() => setImgFailed(true)}
        />
      ) : (
        initial
      )}
    </span>
  )
}

export const LobbyAvatarStack = memo(function LobbyAvatarStack({
  members,
}: {
  members?: RoomMemberPreview[]
}) {
  if (!members || members.length === 0) return null
  return (
    <span className="hs-avatar-stack" aria-hidden="true">
      {members.slice(0, 3).map((member, index) => (
        <AvatarDot key={`${member.nickname}:${index}`} member={member} />
      ))}
    </span>
  )
})

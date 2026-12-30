import React, { useLayoutEffect, useMemo, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import { type Line, type Theme } from '@/types';
import type { CappellaIntensityConfig, CappellaMessage, ChatSide } from '@/components/visualizer/cappella/cappellaTypes';
import { DEFAULT_CHAR_FADE_MS, LEFT_AVATAR_INDICES, RIGHT_AVATAR_INDEX } from '@/components/visualizer/cappella/cappellaConstants';
import { getCharacterRevealPlan } from '@/components/visualizer/cappella/cappellaReveal';
import { formatTimestamp, getAvatarPosition } from '@/components/visualizer/cappella/cappellaMessageLayout';

// Override from furry-maimai-fork/folia-lite (upstream PR chthollyphile/folia-major#1553).
// Prevents bubble height clipping during character-by-character CJK reveal.

export const CappellaAvatar: React.FC<{
    avatarUrl?: string | null;
    avatarIndex: number;
    theme: Theme;
    side: ChatSide;
    useAvatarGridCrop: boolean;
}> = ({ avatarUrl, avatarIndex, theme, side, useAvatarGridCrop }) => {
    const shouldUseAvatarGridCrop = useAvatarGridCrop || !avatarUrl;
    const resolvedIndex = shouldUseAvatarGridCrop
        ? (side === 'right' ? RIGHT_AVATAR_INDEX : LEFT_AVATAR_INDICES[avatarIndex % LEFT_AVATAR_INDICES.length])
        : avatarIndex;
    const avatarPosition = getAvatarPosition(resolvedIndex);

    return (
        <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: 0.2, ease: 'easeOut' }}
            className="h-10 w-10 shrink-0 overflow-hidden rounded-full border shadow-lg"
            style={{
                borderColor: 'rgba(255,255,255,0.24)',
                backgroundColor: theme.secondaryColor,
                backgroundImage: avatarUrl
                    ? `url("${avatarUrl}")`
                    : `linear-gradient(135deg, ${theme.primaryColor}, ${theme.accentColor})`,
                backgroundClip: 'padding-box',
                backgroundPosition: shouldUseAvatarGridCrop ? avatarPosition.backgroundPosition : 'center',
                backgroundRepeat: 'no-repeat',
                backgroundSize: shouldUseAvatarGridCrop ? avatarPosition.backgroundSize : 'cover',
            }}
        />
    );
};

export const CappellaText: React.FC<{
    message: CappellaMessage;
}> = ({ message }) => {
    if (message.kind === 'title') {
        return <>{message.text}</>;
    }

    if (message.kind === 'emo') {
        return null;
    }

    return <>{message.line.fullText}</>;
};

export const CappellaTimestamp: React.FC<{
    line: Line;
    color: string;
    isVisible: boolean;
    style?: React.CSSProperties;
}> = ({ line, color, isVisible, style }) => {
    if (!isVisible) {
        return null;
    }

    return (
        <motion.span
            initial={{ opacity: 0, y: 4 }}
            animate={{ opacity: 0.62, y: 0 }}
            transition={{ duration: 0.18, ease: 'easeOut' }}
            className="pointer-events-none absolute text-[11px] font-medium tabular-nums"
            style={{ color, ...style }}
        >
            {formatTimestamp(line.endTime)}
        </motion.span>
    );
};

export const AnimatedBubbleFrame: React.FC<{
    children: React.ReactNode;
    className: string;
    floatingAdornment?: React.ReactNode;
    targetSize?: { width: number; height: number; };
    isActive: boolean;
    style: React.CSSProperties;
}> = ({ children, className, floatingAdornment, targetSize, isActive, style }) => {
    const bubbleRef = useRef<HTMLDivElement>(null);
    const [heightFloor, setHeightFloor] = useState(0);

    useLayoutEffect(() => {
        if (!targetSize || !isActive) {
            setHeightFloor(0);
            return;
        }
        const bubble = bubbleRef.current;
        if (!bubble) return;
        const renderedHeight = bubble.offsetHeight;
        setHeightFloor(current => renderedHeight > current ? renderedHeight : current);
    }, [children, isActive, targetSize]);

    const minBubbleHeight = targetSize
        ? Math.max(typeof style.minHeight === 'number' ? style.minHeight : 0, heightFloor)
        : style.minHeight;

    return (
        <motion.div
            className="relative shrink-0"
            animate={targetSize ? { width: targetSize.width } : {}}
            transition={{
                ...(targetSize ? {
                    width: { duration: 0.2, ease: 'easeOut' as const },
                } : {}),
            }}
            style={{
                width: targetSize ? targetSize.width : 'fit-content',
                height: 'auto',
            }}
        >
            <motion.div
                ref={bubbleRef}
                className={className}
                style={{
                    ...style,
                    width: '100%',
                    height: 'auto',
                    minHeight: minBubbleHeight,
                    overflow: 'hidden',
                    whiteSpace: 'pre-wrap',
                    overflowWrap: 'anywhere',
                }}
            >
                {children}
            </motion.div>
            {floatingAdornment}
        </motion.div>
    );
};

export const ActiveCappellaText: React.FC<{
    line: Line;
    visibleCharacterCount: number;
}> = ({ line, visibleCharacterCount }) => {
    const revealPlan = useMemo(() => getCharacterRevealPlan(line), [line]);
    const visibleCharacters = revealPlan.characters.slice(0, Math.max(0, visibleCharacterCount));
    const visibleFadeDurations = revealPlan.fadeDurationsMs.slice(0, Math.max(0, visibleCharacterCount));

    return (
        <span>
            {visibleCharacters.map((character, index) => (
                <span
                    key={`${index}-${character}`}
                    style={{
                        animationName: 'cappella-char-fade',
                        animationDuration: `${visibleFadeDurations[index] ?? DEFAULT_CHAR_FADE_MS}ms`,
                        animationTimingFunction: 'ease-out',
                    }}
                >
                    {character}
                </span>
            ))}
        </span>
    );
};

export const CappellaBubbleGlow: React.FC<{
    isActive: boolean;
    isRight: boolean;
    motionConfig: CappellaIntensityConfig['motion'];
}> = ({ isActive, isRight, motionConfig }) => {
    if (!isActive) {
        return null;
    }

    const glowAlpha = isRight ? motionConfig.glowRightAlpha : motionConfig.glowLeftAlpha;
    const glowColor = `rgba(255,255,255,${glowAlpha})`;

    return (
        <div
            className="pointer-events-none absolute inset-y-0 left-0"
            style={{
                width: '200%',
                opacity: motionConfig.glowOpacity,
                background: `linear-gradient(105deg, transparent 0%, ${glowColor} 23%, transparent 34%, transparent 50%, transparent 50%, ${glowColor} 73%, transparent 84%, transparent 100%)`,
                animation: `cappella-bubble-glow-pan ${motionConfig.glowDuration}s linear infinite`,
                willChange: 'transform',
            }}
        />
    );
};

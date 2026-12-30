const entries = import.meta.glob(
  "../.work/src/components/visualizer/*/entry.tsx",
  { eager: true },
) as Record<string, { default: any }>;
const upstreamEntries = Object.values(entries).map(
  (module) => module.default,
);
const blankEntry = {
  mode: "blank",
  labelFallback: "纯背景",
  render: () => null,
};
export const stageEntries = upstreamEntries.some(
  (entry) => entry.mode === "blank",
)
  ? upstreamEntries
  : [...upstreamEntries, blankEntry];
const backgrounds = import.meta.glob(
  [
    "../.work/src/components/visualizer/backgrounds/common/entry.tsx",
    "../.work/src/components/visualizer/backgrounds/latent/entry.tsx",
    "../.work/src/components/visualizer/backgrounds/monet/entry.tsx",
    "../.work/src/components/visualizer/backgrounds/nomand/entry.tsx",
    "../.work/src/components/visualizer/backgrounds/sora/entry.tsx",
  ],
  { eager: true },
) as Record<string, { default: any }>;
export const backgroundEntries = Object.values(backgrounds)
  .map((module) => module.default)
  .sort((a, b) => a.order - b.order);

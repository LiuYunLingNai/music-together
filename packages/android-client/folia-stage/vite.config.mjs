import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwind from "@tailwindcss/vite";
import path from "node:path";
import fs from "node:fs";
import { icuFoliaDataPlugin } from "./.work/dev/icuFolia/icuFoliaDataPlugin.mjs";

const source = path.resolve(".work/src");
const hostModules = {
  "components/visualizer/VisualizerShell.tsx": "VisualizerShell.tsx",
  "components/visualizer/still/VisualizerStill.tsx": "StillStage.tsx",
  "components/visualizer/registry.tsx": "registry.tsx",
  "hooks/useReducedMotionFor.ts": "reducedMotion.ts",
  "components/visualizer/renderQuality/lyricRenderQualityPin.ts":
    "renderQuality.ts",
  "services/analysis/drumHits.ts": "analysis.ts",
  "services/analysis/vocalEnvelope.ts": "analysis.ts",
  "services/db.ts": "db.ts",
  "utils/lyrics/parserCore.ts": "interlude.ts",
  "services/phoneInsets.ts": "phoneInsets.ts",
  "i18n/config.ts": "i18n.ts",
  "utils/localMetadataWorkerClient.ts": "localMetadata.ts",
  "services/navidromeService.ts": "navidromeService.ts",
  "mods/folium/registries/tunings.tsx": "foliumTunings.ts",
  "components/modal/settings/pages/integration/market/MarketEntryButton.tsx":
    "MarketEntryButton.tsx",
};
for (const store of [
  "usePlaybackStore",
  "useVisualizerSettingsStore",
  "useAudioSettingsStore",
  "useAppViewStore",
  "useVideoLayerSettingsStore",
  "usePlayerChromeSettingsStore",
  "useBottomDockStore",
  "useThemeSettingsStore",
  "useGyroSettingsStore",
  "useStatusMessageStore",
]) {
  hostModules["stores/" + store + ".ts"] = "hostStores.ts";
}

// Mirror folia-lite's tolerant regex patch helper: runs in enforce:'pre' before Vite/TS strips types.
const patchCode = (code, rules, label, optional = false) => {
  let next = code;
  for (const [pattern, replacement, name] of rules) {
    const before = next;
    next = next.replace(pattern, replacement);
    if (next === before) {
      if (optional) {
        console.warn(`[folia-patch] ${label}: "${name}" unmatched (upstream changed?), skipped`);
        continue;
      }
      throw new Error(`[folia-patch] ${label}: "${name}" failed to match source`);
    }
  }
  return next;
};

export default defineConfig({
  base: "/assets/folia/",
  plugins: [
    {
      name: "folia-lite-cappella-overrides",
      enforce: "pre",
      resolveId(id) {
        if (id.includes("?upstream")) return null;
        const clean = id.split("?")[0].replaceAll("\\", "/");
        const match = clean.match(/(?:^|\/)(CappellaMessageRow|CappellaBubbleParts)(?:\.tsx?)?$/);
        if (!match) return null;
        return path.resolve("src/overrides/cappella", `${match[1]}.tsx`);
      },
    },
    {
      name: "native-host-boundaries",
      enforce: "pre",
      resolveId(id, importer) {
        if (!importer) return;
        const raw = id.split("?")[0];
        const norm = (p) => p.replaceAll("\\", "/").toLowerCase();
        const candidate = norm(
          raw.startsWith("@/")
            ? path.resolve(source, raw.slice(2))
            : raw.startsWith(".")
              ? path.resolve(path.dirname(importer), raw)
              : path.isAbsolute(raw)
                ? raw
                : "",
        );
        if (!candidate) return;
        for (const [file, replacement] of Object.entries(hostModules)) {
          const original = norm(path.join(source, file));
          if (
            candidate === original ||
            candidate === original.replace(/\.(tsx?|jsx?)$/, "")
          ) {
            return path.resolve("src", replacement);
          }
        }
      },
      transform(code, id) {
        const file = id.replaceAll("\\", "/");
        if (file.endsWith("/shared/CustomSelect.tsx")) {
          return patchCode(
            code,
            [
              [
                /const handleScroll = \(event: Event\) => \{[\s\S]*?\n\s*\};\n\n\s*updateDropdownPosition\(\);\n\s*window\.addEventListener\('resize', updateDropdownPosition\);\n\s*window\.addEventListener\('scroll', handleScroll, true\);/,
                `updateDropdownPosition();
        const anchorRect = containerRef.current?.getBoundingClientRect();
        const handleScroll = (event: Event) => {
            if (menuRef.current?.contains(event.target as Node)) {
                return;
            }
            if (compact) {
                const nextRect = containerRef.current?.getBoundingClientRect();
                if (
                    anchorRect &&
                    nextRect &&
                    Math.abs(nextRect.top - anchorRect.top) < 1 &&
                    Math.abs(nextRect.left - anchorRect.left) < 1
                ) {
                    return;
                }
                close();
            } else {
                updateDropdownPosition();
            }
        };

        window.addEventListener('resize', updateDropdownPosition);
        window.addEventListener('scroll', handleScroll, true);`,
                "ignore pre-open queued scroll",
              ],
            ],
            "CustomSelect",
          );
        }
        if (file.endsWith("/tempera/TemperaSettingsPanel.tsx")) {
          return patchCode(
            code,
            [
              [
                /(\{DEPTH_CONTROLS\.map\(control\s*=>\s*\(\s*<SliderRow[\s\S]*?key=\{control\.key\})/,
                '$1\n                        disabled\n                        note="此效果依赖尚未接入的智能拍点分析"',
                "disable depth sliders",
              ],
              [
                /<Row\s+label=\{t\(['"]options\.temperaDepthStrength['"]\)\}\s+hint=\{t\(['"]options\.temperaDepthStrengthHint['"]\)\}\s*\/>/,
                '<Row label={t(\'options.temperaDepthStrength\')} hint="此效果依赖尚未接入的智能拍点分析" />',
                "explain depth strength",
              ],
            ],
            "TemperaSettingsPanel",
          );
        }
        if (file.endsWith("/partita/PartitaChunk.tsx")) {
          return patchCode(
            code,
            [
              [/useMemo,\s*useState/, "useMemo, useState, useEffect", "import useEffect"],
              [
                /useState<'waiting' \| 'active' \| 'passed'>\('waiting'\)/,
                `useState<'waiting' | 'active' | 'passed'>(() => {
              const now = currentTime.get();
              const end = getGlowWordActiveEndTime(chunkWords[chunkWords.length - 1], renderProfile);
              return now > end ? 'passed' : now >= chunkWords[0].startTime - renderProfile.wordLookahead ? 'active' : 'waiting';
            })`,
                "init chunk status from clock",
              ],
              [
                /const activeColor\s*=/,
                `useEffect(() => {
              const now = currentTime.get();
              setChunkStatus(now > chunkEndTime ? 'passed' : now >= chunkStartTime - renderProfile.wordLookahead ? 'active' : 'waiting');
            }, [chunkWords, renderProfile, currentTime, chunkStartTime, chunkEndTime]);
            const activeColor =`,
                "sync chunk status effect",
              ],
            ],
            "PartitaChunk",
          );
        }
        if (file.endsWith("/visualizer/GlowWord.tsx")) {
          return patchCode(
            code,
            [
              [/useMemo,\s*useState/, "useMemo, useState, useEffect", "import useEffect"],
              [
                /useState<'waiting' \| 'active' \| 'passed'>\('waiting'\)/,
                `useState<'waiting' | 'active' | 'passed'>(() => {
              const now = currentTime.get();
              const end = getGlowWordActiveEndTime(word, renderProfile);
              return now > end ? 'passed' : now >= word.startTime - renderProfile.wordLookahead ? 'active' : 'waiting';
            })`,
                "init word status from clock",
              ],
              [
                /const graphemeTimings\s*=/,
                `useEffect(() => {
              const now = currentTime.get();
              setStatus(now > activeEndTime ? 'passed' : now >= word.startTime - renderProfile.wordLookahead ? 'active' : 'waiting');
            }, [word, renderProfile, currentTime, activeEndTime]);
            const graphemeTimings =`,
                "sync word status effect",
              ],
            ],
            "GlowWord",
          );
        }
      },
    },
    react(),
    tailwind(),
    icuFoliaDataPlugin(),
    {
      name: "upstream-source-manifest",
      generateBundle() {
        const modules = [...this.getModuleIds()].filter((id) =>
          id.replaceAll("\\", "/").includes("/.work/"),
        );
        fs.writeFileSync(
          ".work/modules.json",
          JSON.stringify(modules, null, 2),
        );
      },
    },
  ],
  resolve: {
    alias: [
      { find: "@folia/folium-source-kit", replacement: path.resolve("src/foliumSourceKit.ts") },
      { find: "@", replacement: source },
    ],
  },
  build: { target: "es2022", outDir: "dist", emptyOutDir: true },
  define: {
    __APP_VERSION__: JSON.stringify("android-stage"),
    __BUILD_COMMIT__: JSON.stringify("dee99ca4"),
    __BUILD_KIND__: JSON.stringify("stable"),
    __BUILD_REPO__: JSON.stringify(""),
  },
});

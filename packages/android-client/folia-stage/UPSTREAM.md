# Folia stage sources

Source: https://github.com/chthollyphile/folia-major
Mobile overrides: https://github.com/furry-maimai-fork/folia-lite (Cappella PR #1553, `resolveId` + `enforce: 'pre'` regex patch architecture)

Revision: dee99ca420944f16d0f54c6a318ccfe04f7654ce
License: AGPL-3.0 (LICENSE.folia). Original copyright notices are preserved.

The renderer is embedded as local web assets. Native Android owns playback, authentication and room control. Host adaptations are in `src/`, mobile overrides from `folia-lite` live in `src/overrides/`, and build-time module overrides / tolerant patches live in `vite.config.mjs`.

The snapshot includes the upstream built-in stage entries (including `miro`, `metaphor`, `tune`), settings panels, settings kit, visual asset helpers, and five offline background entries (`common`, `latent`, `monet`, `nomand`, `sora`). The deprecated `folia-sonnet`-only `kinetic` (JIZURA), `prompt`, `sonic`, and `particles` entries are intentionally omitted. `scripts/snapshot.mjs` expands the source dependency closure from a checkout at the revision above; the source archive SHA-256 is recorded in `upstream-source.sha256`.

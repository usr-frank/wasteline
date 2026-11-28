#!/usr/bin/env bash
# Builds the "The Coast" world preset from vanilla's overworld terrain data.
# Copies vanilla's terrain shaping (offset, factor, jaggedness, depth, sloped_cheese) and the overworld
# noise settings, rewired to read continentalness from wasteline:coast/continents, which mixes vanilla
# continentalness with the wasteline:coastline density function (sea to the south of the coast).
# Run from the repo root after a build (needs build/moddev/artifacts/minecraft-patched-*-merged.jar).
set -euo pipefail
JAR=$(ls build/moddev/artifacts/minecraft-patched-*-merged.jar | head -1)
OUT=src/main/resources/data/wasteline/worldgen
mkdir -p "$OUT/density_function/coast" "$OUT/noise_settings"
rewire() {
  sed -E 's#"minecraft:overworld/(continents|offset|factor|jaggedness|depth|sloped_cheese)"#"wasteline:coast/\1"#g'
}
for f in offset factor jaggedness depth sloped_cheese; do
  unzip -p "$JAR" "data/minecraft/worldgen/density_function/overworld/$f.json" | rewire > "$OUT/density_function/coast/$f.json"
done
unzip -p "$JAR" data/minecraft/worldgen/noise_settings/overworld.json | rewire > "$OUT/noise_settings/coast.json"
echo "wrote coast density functions and noise settings"

import { readFileSync } from "node:fs";

const kotlinPath = "app/src/main/java/ir/tailorpro/app/PatternEngineCatalog.kt";
const enginePaths = [
  "app/src/main/assets/tailorpro/index.html",
  "app/src/main/assets/tailorpro/addon.js",
];

const kotlin = readFileSync(kotlinPath, "utf8");
const engine = enginePaths.map(path => readFileSync(path, "utf8")).join("\n");
const profiles = [...kotlin.matchAll(/PatternEngineProfile\(\s*"([^"]+)"/g)]
  .map(match => match[1]);
const inferredStart = kotlin.indexOf("private fun inferredProfile");
const inferredEnd = kotlin.indexOf("fun profileFor", inferredStart);
if (inferredStart < 0 || inferredEnd < 0) {
  throw new Error("Could not locate inferredProfile() for engine model verification");
}
const inferredProfiles = [...kotlin.slice(inferredStart, inferredEnd)
  .matchAll(/PatternEngineProfile\\(\\s*"([^"]+)"/g)]
  .map(match => match[1]);
const declaredModels = [
  ...[...engine.matchAll(/(?:^|\n)\s*(?:A|add)\([^,\n]*,\s*(['"])(.*?)\1/gm)]
    .map(match => match[2]),
  // The men's model helper takes the model name as its first argument.
  ...[...engine.matchAll(/(?:^|[^A-Za-z0-9_$])mn\(\s*(['"])(.*?)\1/g)]
    .map(match => match[2]),
];

const profileNames = [...new Set([...profiles, ...inferredProfiles])];
const modelNames = new Set(declaredModels);
const missing = profileNames.filter(name => !modelNames.has(name));

console.log("Kotlin explicit engine profiles: " + profiles.length);\nconsole.log("Kotlin inferred engine profiles: " + inferredProfiles.length);\nconsole.log("Kotlin unique engine models to verify: " + profileNames.length);
console.log("JavaScript model declarations: " + modelNames.size);
if (missing.length) {
  console.error("PATTERN_ENGINE_MODELS_MISSING=" + missing.join("|"));
  process.exitCode = 1;
} else {
  console.log("PATTERN_ENGINE_MODEL_NAMES=OK");
}

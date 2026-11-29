import { readFileSync } from "node:fs";

const kotlinPath = "app/src/main/java/ir/tailorpro/app/PatternEngineCatalog.kt";
const enginePaths = [
  "app/src/main/assets/tailorpro/index.html",
  "app/src/main/assets/tailorpro/addon.js",
];

const patternUi = readFileSync(enginePaths[0], "utf8");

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
  .matchAll(/PatternEngineProfile\(\s*"([^"]+)"/g)]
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

console.log("Kotlin explicit engine profiles: " + profiles.length);
console.log("Kotlin inferred engine profiles: " + inferredProfiles.length);
console.log("Kotlin unique engine models to verify: " + profileNames.length);
console.log("JavaScript model declarations: " + modelNames.size);
if (missing.length) {
  console.error("PATTERN_ENGINE_MODELS_MISSING=" + missing.join("|"));
  process.exitCode = 1;
} else {
  console.log("PATTERN_ENGINE_MODEL_NAMES=OK");
}

// The HTML page is the single owner of addon.js loading. The Android host must
// configure the already-loaded page, not evaluate the same addon a second time.
const activitySource = readFileSync("app/src/main/java/ir/tailorpro/app/TailorProPatternActivity.kt", "utf8");
if (!patternUi.includes('<script src="addon.js"></script>')) {
  throw new Error("Pattern HTML must load addon.js exactly through its declared script entry point");
}
if (/assets\.open\("tailorpro\/addon\.js"\)|evaluateJavascript\(it,\s*null\)/.test(activitySource)) {
  throw new Error("Android host must not inject addon.js after the HTML page has loaded");
}
console.log("PATTERN_ADDON_SINGLE_LOAD=OK");

const renderStart = patternUi.indexOf("function render(){");
const renderEnd = patternUi.indexOf("\nfunction pages()", renderStart);
if (renderStart < 0 || renderEnd < 0) {
  throw new Error("Could not locate render() for saved-draft dirty-state verification");
}
const renderBody = patternUi.slice(renderStart, renderEnd);
if (!/if\s*\(window\.tpDraftId\)\s*window\.tpDraftDirty\s*=\s*true/.test(renderBody)) {
  throw new Error("Pattern edits must mark an existing saved draft as dirty before it can be updated");
}
if (!patternUi.includes("Android.updatePatternDraft(window.tpDraftId,source)")) {
  throw new Error("Pattern UI must route dirty saved drafts through updatePatternDraft()");
}
console.log("PATTERN_DRAFT_UPDATE_TRACKING=OK");

const packMatch = patternUi.match(/function pack\\(items,FW\\)\\{[\\s\\S]*?\\n\\}/);
if (!packMatch) throw new Error("Could not locate fabric packing function");
const pack = new Function(packMatch[0] + "; return pack;")();
const validPackHeight = pack([{ w: 20, h: 10 }], 30);
if (Math.abs(validPackHeight - 14) > 1e-9) {
  throw new Error("Valid fabric packing height is incorrect: " + validPackHeight);
}
let oversizedRejected = false;
try { pack([{ w: 27, h: 10 }], 30); } catch (error) {
  oversizedRejected = /عرض مفید پارچه/.test(String(error && error.message));
}
if (!oversizedRejected) throw new Error("Fabric packing must reject a piece wider than usable fabric width");
if (/items\\.push\\(\\{\\s*cal:1/.test(renderBody)) {
  throw new Error("Calibration square must not be included in fabric consumption packing");
}
if (!/calibrationY=H\\+2/.test(renderBody) || !/Hprint=H\\+14/.test(renderBody)) {
  throw new Error("Calibration square must be rendered below the fabric layout, outside consumption height");
}
console.log("FABRIC_PACKING_WIDTH_GUARD=OK");
console.log("FABRIC_CALIBRATION_EXCLUDED_FROM_CONSUMPTION=OK");

const cubicMatch = engine.match(/const cub=\(a,b,c,d,n=16\)=>\{[\s\S]*?\};/);
if (!cubicMatch) {
  throw new Error("Could not locate cubic Bézier sampler");
}
const cubicSampler = new Function(cubicMatch[0] + "; return cub;")();
const cubicMidpoint = cubicSampler([0, 0], [0, 10], [10, 10], [10, 0], 2)[0];
const cubicExpected = [5, 7.5];
if (cubicMidpoint.some((value, index) => !Number.isFinite(value) || Math.abs(value - cubicExpected[index]) > 1e-12)) {
  throw new Error("Cubic Bézier Bernstein coefficients are incorrect: " + JSON.stringify(cubicMidpoint));
}
console.log("CUBIC_BEZIER_BERNSTEIN=OK");

const offsetMatch = patternUi.match(/function offs\(P,d\)\{[\s\S]*?\n\}/);
if (!offsetMatch) {
  throw new Error("Could not locate seam allowance offset function");
}
const offset = new Function(offsetMatch[0] + "; return offs;")();
for (const origin of [0, 1e6, 1e9, 1e12, 1e15]) {
  const square = [
    [origin, origin],
    [origin + 10, origin],
    [origin + 10, origin + 10],
    [origin, origin + 10],
  ];
  const expanded = offset(square, [1, 1, 1, 1]);
  const displacement = [expanded[0][0] - square[0][0], expanded[0][1] - square[0][1]];
  if (displacement.some((value, index) => Math.abs(value - [-1, -1][index]) > 1e-6)) {
    throw new Error("Seam offset orientation changed under translation at origin " + origin + ": " + JSON.stringify(displacement));
  }
}
console.log("SEAM_OFFSET_TRANSLATION_INVARIANCE=OK");

const clockwiseSquare = [[0,0],[0,10],[10,10],[10,0]];
const clockwiseOffset = offset(clockwiseSquare, [1,1,1,1]);
const clockwiseDisplacement = [
  clockwiseOffset[0][0] - clockwiseSquare[0][0],
  clockwiseOffset[0][1] - clockwiseSquare[0][1]
];
if (clockwiseDisplacement.some((value,index)=>Math.abs(value-[-1,-1][index])>1e-9)) {
  throw new Error("Clockwise seam offset orientation is incorrect: " + JSON.stringify(clockwiseDisplacement));
}
const zeroOffset = offset([[0,0],[10,0],[10,10],[0,10]],[0,0,0,0]);
if (zeroOffset.some((point,index)=>point.some((value,axis)=>Math.abs(value-[[0,0],[10,0],[10,10],[0,10]][index][axis])>1e-9))) {
  throw new Error("Zero seam allowance must preserve the original polygon");
}
console.log("SEAM_OFFSET_ORIENTATION_AND_ZERO_ALLOWANCE=OK");


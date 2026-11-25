import { spawnSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const suiteDir = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(suiteDir, "..");
const windows = process.platform === "win32";
const wrapper = windows ? ".\\mvnw.cmd" : "./mvnw";
const secondary = process.argv.includes("--secondary");
const pom = secondary ? "../sugar_with_bro/pom.xml" : "../sugar_with_bro/model-tests-pom.xml";
const args = ["-B", "-f", pom, ...(secondary ? [] : ["-Pcuda", "-Dasl.cuda.required=true"]),
  "test", ...process.argv.slice(2).filter(arg => arg !== "--secondary")];

console.log(secondary ? "=== Secondary dictionary/transcript tests ===" : "=== Primary image-to-model prediction tests ===");
console.log(secondary ? "Backend behavior checks.\n" : "36 labeled images -> existing CUDA model -> expected vs actual label. No training.\n");
const result = spawnSync(wrapper, args, {
  cwd: path.join(rootDir, "coffee_with_bro"),
  shell: windows,
  encoding: "utf8",
  maxBuffer: 20 * 1024 * 1024,
});
const output = (result.stdout ?? "") + (result.stderr ?? "");
process.stdout.write(output);
const outputDir = path.join(suiteDir, "target", ...(secondary ? ["secondary"] : ["model-tests"]));
mkdirSync(outputDir, { recursive: true });
writeFileSync(path.join(outputDir, "test-output.txt"), output);
if (!secondary) writeFileSync(path.join(suiteDir, "target", "test-output.txt"), output);
if (result.error) console.error(result.error.message);
console.log(`\nSaved output: ${path.relative(rootDir, outputDir)}/test-output.txt`);
console.log(`JUnit reports: sugar_with_bro/target/${secondary ? "" : "model-tests/"}surefire-reports/`);
process.exit(result.status ?? 1);

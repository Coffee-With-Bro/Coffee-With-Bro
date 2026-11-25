import { existsSync, realpathSync, symlinkSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const suite = path.dirname(fileURLToPath(import.meta.url));
const alias = path.resolve(suite, "..", "scripts");
if (existsSync(alias)) {
  if (realpathSync(alias) !== realpathSync(suite)) {
    throw new Error("scripts already exists and is not an alias of sugar_with_bro; no files changed.");
  }
  console.log("scripts already points to sugar_with_bro.");
} else {
  symlinkSync(process.platform === "win32" ? suite : "sugar_with_bro", alias,
    process.platform === "win32" ? "junction" : "dir");
  console.log("Created scripts -> sugar_with_bro compatibility alias.");
}

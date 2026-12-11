import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { buildObservatory } from "./build.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
buildObservatory();
const target = path.join(root, "export", "unijud-observatory");
fs.rmSync(target, { recursive: true, force: true });
fs.mkdirSync(target, { recursive: true });
for (const name of ["index.html", "styles.css", "app.js", "data.js", "LEEME.txt"]) {
  fs.copyFileSync(path.join(root, "dist", name), path.join(target, name));
}
fs.cpSync(path.join(root, "dist", "vendor"), path.join(target, "vendor"), { recursive: true });
console.log(`Carpeta portable: ${target}`);
console.log("En PowerShell, el ZIP se crea con .\\observatory\\scripts\\observatory.ps1 export");

import { cpSync, existsSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

// javascript 生成器会额外吐 docs/、babelrc、travis 等无关产物，
// 这里只取 src/ 下的运行时代码，其余全部丢弃。
const packageRoot = dirname(dirname(fileURLToPath(import.meta.url)));
const tmpDir = join(packageRoot, ".openapi-tmp");
const srcDir = join(tmpDir, "src");
const targetDir = join(packageRoot, "src", "generated");

if (!existsSync(srcDir)) {
  console.error("[post-gen] 未找到生成产物 .openapi-tmp/src");
  process.exit(1);
}

rmSync(targetDir, { recursive: true, force: true });
cpSync(srcDir, targetDir, { recursive: true });
rmSync(tmpDir, { recursive: true, force: true });

// openapi-generator 的 javascript 模板在「有 required 列表的模型」上会把必填字段
// 渲染两遍，产出 constructor(username, password, username, password) 这种非法代码。
// 这里按出现顺序去重，保留字段语义不变。
function dedupeParams(raw) {
  const seen = new Set();
  const params = [];
  for (const item of raw.split(",").map((s) => s.trim()).filter(Boolean)) {
    if (seen.has(item)) continue;
    seen.add(item);
    params.push(item);
  }
  return params.join(", ");
}

const modelDir = join(targetDir, "model");
let patched = 0;

if (existsSync(modelDir)) {
  for (const file of readdirSync(modelDir).filter((f) => f.endsWith(".js"))) {
    const path = join(modelDir, file);
    const original = readFileSync(path, "utf8");
    const patchedText = original
      .replace(/constructor\(([^)]*)\)/g, (_, args) => `constructor(${dedupeParams(args)})`)
      .replace(/initialize\(obj, ([^)]*)\)/g, (_, args) => `initialize(obj, ${dedupeParams(args)})`);

    if (patchedText !== original) {
      writeFileSync(path, patchedText);
      patched += 1;
    }
  }
}

if (patched > 0) {
  console.log(`[post-gen] 修复 ${patched} 个模型的重复形参`);
}

// 生成器写的是无扩展名的相对导入（'./ApiClient'），Vite 能解析、Node 不能。
// 统一补成 .js，保证同一份代码在打包器和 Node 里行为一致。
function addJsExtension(filePath) {
  const text = readFileSync(filePath, "utf8");
  const next = text.replace(
    /(from\s+['"])(\.[^'"]+?)(['"])/g,
    (match, prefix, specifier, suffix) => {
      if (/\.[a-z0-9]+$/i.test(specifier)) return match;
      return `${prefix}${specifier}.js${suffix}`;
    },
  );
  if (next !== text) writeFileSync(filePath, next);
}

for (const file of readdirSync(targetDir).filter((f) => f.endsWith(".js"))) {
  addJsExtension(join(targetDir, file));
}
for (const sub of ["api", "model"]) {
  const dir = join(targetDir, sub);
  if (!existsSync(dir)) continue;
  for (const file of readdirSync(dir).filter((f) => f.endsWith(".js"))) {
    addJsExtension(join(dir, file));
  }
}

console.log("[post-gen] 已同步生成代码到 src/generated");

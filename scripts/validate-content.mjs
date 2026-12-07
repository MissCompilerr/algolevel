import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import Ajv from "ajv";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, "..");
const schemaPath = path.resolve(repoRoot, "docs/schemas/algorithm.v1.json");
const contentDir = path.resolve(repoRoot, "content/algorithms");

const requireNonEmpty = process.argv.includes("--require-non-empty");
const targetFileArg = process.argv.find((arg) => arg.endsWith(".json"));

function main() {
  if (!fs.existsSync(schemaPath)) {
    console.error(`❌ Schema not found: ${schemaPath}`);
    process.exit(1);
  }

  const schema = JSON.parse(fs.readFileSync(schemaPath, "utf-8"));
  const ajv = new Ajv({ allErrors: true, strict: false });
  const validate = ajv.compile(schema);

  let files = [];
  if (targetFileArg) {
    files = [path.resolve(process.cwd(), targetFileArg)];
  } else if (fs.existsSync(contentDir)) {
    files = fs
      .readdirSync(contentDir)
      .filter((f) => f.endsWith(".json"))
      .sort()
      .map((f) => path.join(contentDir, f));
  }

  if (files.length === 0) {
    if (requireNonEmpty) {
      console.error("❌ No algorithm JSON files found in content/algorithms/.");
      process.exit(1);
    }
    console.log("ℹ️  No algorithm JSON files found yet; schema compiled cleanly.");
    return;
  }

  let hasErrors = false;
  for (const filePath of files) {
    const fileName = path.basename(filePath);
    let data;
    try {
      data = JSON.parse(fs.readFileSync(filePath, "utf-8"));
    } catch (err) {
      console.error(`❌ ${fileName}: Invalid JSON (${err.message})`);
      hasErrors = true;
      continue;
    }

    const valid = validate(data);
    if (!valid) {
      console.error(`❌ ${fileName}: Schema validation failed:`);
      for (const err of validate.errors ?? []) {
        console.error(`   - ${err.instancePath || "/"} ${err.message}`);
      }
      hasErrors = true;
      continue;
    }

    // Semantic checks beyond JSON Schema
    const expectedFilename = `${data.identity.slug}.json`;
    if (!targetFileArg && fileName !== expectedFilename) {
      console.error(`❌ ${fileName}: Filename must match identity.slug (${expectedFilename})`);
      hasErrors = true;
    }

    for (const q of data.quiz) {
      const optionKeys = new Set(q.options.map((o) => o.key));
      if (!optionKeys.has(q.correct_option_key)) {
        console.error(
          `❌ ${fileName}: Quiz '${q.id}' correct_option_key '${q.correct_option_key}' not in options`
        );
        hasErrors = true;
      }
    }

    for (const p of data.practice) {
      const sampleCount = p.test_cases.filter((tc) => !tc.is_hidden).length;
      const hiddenCount = p.test_cases.filter((tc) => tc.is_hidden).length;
      if (sampleCount < 2) {
        console.error(
          `❌ ${fileName}: Practice '${p.slug}' must have at least 2 sample tests (found ${sampleCount})`
        );
        hasErrors = true;
      }
      if (hiddenCount < 8 || hiddenCount > 12) {
        console.error(
          `❌ ${fileName}: Practice '${p.slug}' must have 8-12 hidden tests (found ${hiddenCount})`
        );
        hasErrors = true;
      }
    }

    console.log(
      `✅ ${fileName} (world=${data.identity.world}, renderer=${data.visualization.renderer}, quiz=${data.quiz.length}, practice=${data.practice.length})`
    );
  }

  if (hasErrors) {
    process.exit(1);
  }
}

main();

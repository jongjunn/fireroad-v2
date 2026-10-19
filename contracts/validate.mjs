import { readFile, readdir } from "node:fs/promises";
import Ajv2020 from "ajv/dist/2020.js";
import addFormats from "ajv-formats";

const root = new URL("../", import.meta.url);
const ajv = new Ajv2020({ allErrors: true, strict: true });
addFormats(ajv);
let failed = 0;

function result(name, expected, actual, errors = []) {
  const matches = expected === actual;
  if (!matches) failed++;
  console.log(`| ${name} | ${expected} | ${actual} | ${matches ? "OK" : "FAIL"} |`);
  // 입력값·URL·AJV params 대신 필드 경로와 검증 규칙만 출력한다.
  if (!matches) {
    for (const error of errors) console.error(`  ${error.instancePath || "/"}: ${error.keyword}`);
  }
}

async function json(path) {
  return JSON.parse(await readFile(new URL(path, root), "utf8"));
}

async function examples(group, expectation, validate) {
  const directory = `contracts/examples/${group}/${expectation}`;
  const files = (await readdir(new URL(`${directory}/`, root))).filter(f => f.endsWith(".json")).sort();
  if (files.length === 0) throw new Error(`${directory}: examples 필요`);
  for (const file of files) {
    const path = `${directory}/${file}`;
    const valid = validate(await json(path));
    result(path, expectation, valid ? "valid" : "invalid", validate.errors);
  }
}

async function main() {
  console.log("| 검사 | 기대 | 실제 | 결과 |");
  console.log("| --- | --- | --- | --- |");
  const validators = {};
  for (const name of ["reading", "cctv-api", "route-api"]) {
    validators[name] = ajv.compile(await json(`contracts/${name}.schema.json`));
    result(`schema/${name}`, "compiled", "compiled");
  }
  await examples("reading", "valid", validators.reading);
  await examples("reading", "invalid", validators.reading);
  await examples("cctv-api", "valid", validators["cctv-api"]);
  await examples("route-api", "valid", validators["route-api"]);
  await examples("route-api", "invalid", validators["route-api"]);
  const rows = await json("ai/data/cctv_readings_moran.json");
  if (!Array.isArray(rows) || rows.length === 0) throw new Error("실데이터는 비어 있지 않은 배열이어야 한다");
  for (const [index, row] of rows.entries()) {
    const valid = validators.reading(row);
    result(`data/reading[${index}]`, "valid", valid ? "valid" : "invalid", validators.reading.errors);
  }
  console.log(`실데이터 ${rows.length}건 · 기대 불일치 ${failed}건`);
  process.exitCode = failed ? 1 : 0;
}

main().catch(() => {
  // 파싱·컴파일 예외에 입력값이 포함될 수 있으므로 원문을 로그에 남기지 않는다.
  result("입력 읽기/스키마 컴파일", "success", "error");
  process.exitCode = 1;
});

import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, "..");
const contentDir = path.resolve(repoRoot, "content/algorithms");

const PYTHON_DISPATCH = {
  "binary-search-exact": "binary_search(tc['nums'], tc['target'])",
  "binary-search-lower-bound": "lower_bound(tc['nums'], tc['target'])",
  "binary-search-rotated-min": "find_min(tc['nums'])",
  "bfs-level-order-traversal":
    "bfs({int(k): v for k, v in tc['adj'].items()}, tc['start'])",
  "bfs-shortest-path-unweighted":
    "shortest_distance({int(k): v for k, v in tc['adj'].items()}, tc['start'], tc['target'])",
  "bfs-rotting-grid": "oranges_rotting([list(r) for r in tc['grid']])",
  "merge-sort-array": "merge_sort(tc['nums'])",
  "merge-sort-count-inversions": "count_inversions(tc['nums'])",
  "merge-two-sorted-lists": "merge_sorted(tc['left'], tc['right'])",
};

function encodeTestCasesText(slug, testCases) {
  const lines = [String(testCases.length)];
  for (const tc of testCases) {
    const inp = tc.input;
    if (slug === "binary-search-exact" || slug === "binary-search-lower-bound") {
      lines.push(`${inp.nums.length} ${inp.target}`);
      lines.push(inp.nums.join(" "));
    } else if (slug === "binary-search-rotated-min" || slug === "merge-sort-array" || slug === "merge-sort-count-inversions") {
      lines.push(String(inp.nums.length));
      lines.push(inp.nums.join(" "));
    } else if (slug === "merge-two-sorted-lists") {
      lines.push(`${inp.left.length} ${inp.right.length}`);
      lines.push(inp.left.join(" "));
      lines.push(inp.right.join(" "));
    } else if (slug === "bfs-level-order-traversal") {
      const entries = Object.entries(inp.adj);
      lines.push(`${entries.length} ${inp.start}`);
      for (const [k, nbrs] of entries) {
        lines.push(`${k} ${nbrs.length} ${nbrs.join(" ")}`.trim());
      }
    } else if (slug === "bfs-shortest-path-unweighted") {
      const entries = Object.entries(inp.adj);
      lines.push(`${entries.length} ${inp.start} ${inp.target}`);
      for (const [k, nbrs] of entries) {
        lines.push(`${k} ${nbrs.length} ${nbrs.join(" ")}`.trim());
      }
    } else if (slug === "bfs-rotting-grid") {
      const rows = inp.grid.length;
      const cols = inp.grid[0].length;
      lines.push(`${rows} ${cols}`);
      for (const row of inp.grid) {
        lines.push(row.join(" "));
      }
    } else {
      throw new Error(`Unsupported problem slug: ${slug}`);
    }
  }
  return lines.join("\n") + "\n";
}

function formatExpected(val) {
  if (Array.isArray(val)) return val.join(",");
  return String(val);
}

function javaMainFor(slug) {
  const header = `import java.io.*;\nimport java.util.*;\n\npublic class Main {\n  static String fmtArr(int[] a) {\n    StringBuilder sb = new StringBuilder();\n    for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(","); sb.append(a[i]); }\n    return sb.toString();\n  }\n  static String fmtList(List<Integer> a) {\n    StringBuilder sb = new StringBuilder();\n    for (int i = 0; i < a.size(); i++) { if (i > 0) sb.append(","); sb.append(a.get(i)); }\n    return sb.toString();\n  }\n  public static void main(String[] args) throws Exception {\n    Scanner sc = new Scanner(new File(args[0]));\n    int t = sc.nextInt();\n    for (int tc = 0; tc < t; tc++) {\n`;
  const footer = `    }\n  }\n}\n`;

  if (slug === "binary-search-exact") {
    return `${header}      int n = sc.nextInt(), target = sc.nextInt();\n      int[] nums = new int[n];\n      for (int i = 0; i < n; i++) nums[i] = sc.nextInt();\n      System.out.println(Solution.binarySearch(nums, target));\n${footer}`;
  }
  if (slug === "binary-search-lower-bound") {
    return `${header}      int n = sc.nextInt(), target = sc.nextInt();\n      int[] nums = new int[n];\n      for (int i = 0; i < n; i++) nums[i] = sc.nextInt();\n      System.out.println(Solution.lowerBound(nums, target));\n${footer}`;
  }
  if (slug === "binary-search-rotated-min") {
    return `${header}      int n = sc.nextInt();\n      int[] nums = new int[n];\n      for (int i = 0; i < n; i++) nums[i] = sc.nextInt();\n      System.out.println(Solution.findMin(nums));\n${footer}`;
  }
  if (slug === "merge-sort-array") {
    return `${header}      int n = sc.nextInt();\n      int[] nums = new int[n];\n      for (int i = 0; i < n; i++) nums[i] = sc.nextInt();\n      System.out.println(fmtArr(Solution.mergeSort(nums)));\n${footer}`;
  }
  if (slug === "merge-sort-count-inversions") {
    return `${header}      int n = sc.nextInt();\n      int[] nums = new int[n];\n      for (int i = 0; i < n; i++) nums[i] = sc.nextInt();\n      System.out.println(Solution.countInversions(nums));\n${footer}`;
  }
  if (slug === "merge-two-sorted-lists") {
    return `${header}      int n = sc.nextInt(), m = sc.nextInt();\n      int[] l = new int[n], r = new int[m];\n      for (int i = 0; i < n; i++) l[i] = sc.nextInt();\n      for (int i = 0; i < m; i++) r[i] = sc.nextInt();\n      System.out.println(fmtArr(Solution.mergeSorted(l, r)));\n${footer}`;
  }
  if (slug === "bfs-level-order-traversal") {
    return `${header}      int n = sc.nextInt(), start = sc.nextInt();\n      Map<Integer, List<Integer>> adj = new HashMap<>();\n      for (int i = 0; i < n; i++) {\n        int k = sc.nextInt(), deg = sc.nextInt();\n        List<Integer> nbrs = new ArrayList<>();\n        for (int j = 0; j < deg; j++) nbrs.add(sc.nextInt());\n        adj.put(k, nbrs);\n      }\n      System.out.println(fmtList(Solution.bfs(adj, start)));\n${footer}`;
  }
  if (slug === "bfs-shortest-path-unweighted") {
    return `${header}      int n = sc.nextInt(), start = sc.nextInt(), target = sc.nextInt();\n      Map<Integer, List<Integer>> adj = new HashMap<>();\n      for (int i = 0; i < n; i++) {\n        int k = sc.nextInt(), deg = sc.nextInt();\n        List<Integer> nbrs = new ArrayList<>();\n        for (int j = 0; j < deg; j++) nbrs.add(sc.nextInt());\n        adj.put(k, nbrs);\n      }\n      System.out.println(Solution.shortestDistance(adj, start, target));\n${footer}`;
  }
  if (slug === "bfs-rotting-grid") {
    return `${header}      int r = sc.nextInt(), c = sc.nextInt();\n      int[][] g = new int[r][c];\n      for (int i = 0; i < r; i++) for (int j = 0; j < c; j++) g[i][j] = sc.nextInt();\n      System.out.println(Solution.orangesRotting(g));\n${footer}`;
  }
  throw new Error(`Unsupported slug for Java: ${slug}`);
}

function cppMainFor(slug, solutionCode) {
  const header = `#include <iostream>\n#include <fstream>\n#include <vector>\n#include <unordered_map>\n#include <unordered_set>\n#include <queue>\n#include <algorithm>\n#include <string>\n#include <utility>\n\n${solutionCode}\n\nstatic void printVec(const std::vector<int>& v) {\n  for (size_t i = 0; i < v.size(); i++) { if (i > 0) std::cout << ","; std::cout << v[i]; }\n  std::cout << "\\n";\n}\nint main(int argc, char** argv) {\n  std::ifstream in(argv[1]);\n  int t; in >> t;\n  for (int tc = 0; tc < t; tc++) {\n`;
  const footer = `  }\n  return 0;\n}\n`;

  if (slug === "binary-search-exact") {
    return `${header}    int n, target; in >> n >> target;\n    std::vector<int> nums(n);\n    for (int i = 0; i < n; i++) in >> nums[i];\n    std::cout << binarySearch(nums, target) << "\\n";\n${footer}`;
  }
  if (slug === "binary-search-lower-bound") {
    return `${header}    int n, target; in >> n >> target;\n    std::vector<int> nums(n);\n    for (int i = 0; i < n; i++) in >> nums[i];\n    std::cout << lowerBound(nums, target) << "\\n";\n${footer}`;
  }
  if (slug === "binary-search-rotated-min") {
    return `${header}    int n; in >> n;\n    std::vector<int> nums(n);\n    for (int i = 0; i < n; i++) in >> nums[i];\n    std::cout << findMin(nums) << "\\n";\n${footer}`;
  }
  if (slug === "merge-sort-array") {
    return `${header}    int n; in >> n;\n    std::vector<int> nums(n);\n    for (int i = 0; i < n; i++) in >> nums[i];\n    printVec(mergeSort(nums));\n${footer}`;
  }
  if (slug === "merge-sort-count-inversions") {
    return `${header}    int n; in >> n;\n    std::vector<int> nums(n);\n    for (int i = 0; i < n; i++) in >> nums[i];\n    std::cout << countInversions(nums) << "\\n";\n${footer}`;
  }
  if (slug === "merge-two-sorted-lists") {
    return `${header}    int n, m; in >> n >> m;\n    std::vector<int> l(n), r(m);\n    for (int i = 0; i < n; i++) in >> l[i];\n    for (int i = 0; i < m; i++) in >> r[i];\n    printVec(mergeSorted(l, r));\n${footer}`;
  }
  if (slug === "bfs-level-order-traversal") {
    return `${header}    int n, start; in >> n >> start;\n    std::unordered_map<int, std::vector<int>> adj;\n    for (int i = 0; i < n; i++) {\n      int k, deg; in >> k >> deg;\n      std::vector<int> nbrs(deg);\n      for (int j = 0; j < deg; j++) in >> nbrs[j];\n      adj[k] = std::move(nbrs);\n    }\n    printVec(bfs(adj, start));\n${footer}`;
  }
  if (slug === "bfs-shortest-path-unweighted") {
    return `${header}    int n, start, target; in >> n >> start >> target;\n    std::unordered_map<int, std::vector<int>> adj;\n    for (int i = 0; i < n; i++) {\n      int k, deg; in >> k >> deg;\n      std::vector<int> nbrs(deg);\n      for (int j = 0; j < deg; j++) in >> nbrs[j];\n      adj[k] = std::move(nbrs);\n    }\n    std::cout << shortestDistance(adj, start, target) << "\\n";\n${footer}`;
  }
  if (slug === "bfs-rotting-grid") {
    return `${header}    int r, c; in >> r >> c;\n    std::vector<std::vector<int>> g(r, std::vector<int>(c));\n    for (int i = 0; i < r; i++) for (int j = 0; j < c; j++) in >> g[i][j];\n    std::cout << orangesRotting(g) << "\\n";\n${footer}`;
  }
  throw new Error(`Unsupported slug for C++: ${slug}`);
}

function assertOutputs(slug, lang, testCases, stdout) {
  const actualLines = stdout.replace(/\r\n/g, "\n").trimEnd().split("\n");
  if (actualLines.length !== testCases.length) {
    throw new Error(
      `[${slug}][${lang}] Expected ${testCases.length} output lines, got ${actualLines.length}:\n${stdout}`
    );
  }
  for (let i = 0; i < testCases.length; i++) {
    const expected = formatExpected(testCases[i].expected_output);
    const actual = actualLines[i].trim();
    if (actual !== expected) {
      throw new Error(
        `[${slug}][${lang}] Test '${testCases[i].label}' failed: expected '${expected}', got '${actual}'`
      );
    }
  }
}

function runPython(problem, tmpDir) {
  const pyFile = path.join(tmpDir, "run.py");
  const jsonFile = path.join(tmpDir, "cases.json");
  fs.writeFileSync(jsonFile, JSON.stringify(problem.test_cases));
  const callExpr = PYTHON_DISPATCH[problem.slug];
  const script = `${problem.reference_solution.python}\nimport json, sys\ncases = json.load(open(sys.argv[1]))\nfor item in cases:\n    tc = item['input']\n    res = ${callExpr}\n    print(','.join(map(str, res)) if isinstance(res, list) else str(res))\n`;
  fs.writeFileSync(pyFile, script);
  const pyBin = process.platform === "win32" ? "python3" : "python3";
  const out = execFileSync(pyBin, [pyFile, jsonFile], { encoding: "utf-8", timeout: 10000 });
  assertOutputs(problem.slug, "python", problem.test_cases, out);
}

function runJava(problem, tmpDir) {
  const solFile = path.join(tmpDir, "Solution.java");
  const mainFile = path.join(tmpDir, "Main.java");
  const dataFile = path.join(tmpDir, "cases.txt");
  fs.writeFileSync(solFile, problem.reference_solution.java);
  fs.writeFileSync(mainFile, javaMainFor(problem.slug));
  fs.writeFileSync(dataFile, encodeTestCasesText(problem.slug, problem.test_cases));
  execFileSync("javac", [solFile, mainFile], { cwd: tmpDir, encoding: "utf-8", timeout: 45000 });
  const out = execFileSync("java", ["-cp", tmpDir, "Main", dataFile], {
    cwd: tmpDir,
    encoding: "utf-8",
    timeout: 30000,
  });
  assertOutputs(problem.slug, "java", problem.test_cases, out);
}

function runCpp(problem, tmpDir) {
  const cppFile = path.join(tmpDir, "main.cpp");
  const binFile = path.join(tmpDir, process.platform === "win32" ? "main.exe" : "main");
  const dataFile = path.join(tmpDir, "cases.txt");
  fs.writeFileSync(cppFile, cppMainFor(problem.slug, problem.reference_solution.cpp));
  fs.writeFileSync(dataFile, encodeTestCasesText(problem.slug, problem.test_cases));
  execFileSync("g++", ["-std=c++17", "-O2", cppFile, "-o", binFile], {
    cwd: tmpDir,
    encoding: "utf-8",
    timeout: 45000,
  });
  const out = execFileSync(binFile, [dataFile], { cwd: tmpDir, encoding: "utf-8", timeout: 10000 });
  assertOutputs(problem.slug, "cpp", problem.test_cases, out);
}

function main() {
  const onlyLang = process.argv.find((a) => a.startsWith("--lang="))?.split("=")[1];
  const langs = onlyLang ? [onlyLang] : ["python", "java", "cpp"];
  const files = fs
    .readdirSync(contentDir)
    .filter((f) => f.endsWith(".json"))
    .sort()
    .map((f) => path.join(contentDir, f));

  let totalRuns = 0;
  for (const filePath of files) {
    const algo = JSON.parse(fs.readFileSync(filePath, "utf-8"));
    for (const problem of algo.practice) {
      for (const lang of langs) {
        const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), `judge-${problem.slug}-${lang}-`));
        try {
          if (lang === "python") runPython(problem, tmpDir);
          else if (lang === "java") runJava(problem, tmpDir);
          else if (lang === "cpp") runCpp(problem, tmpDir);
          else throw new Error(`Unknown language: ${lang}`);
          totalRuns++;
          console.log(`✅ ${problem.slug} [${lang}] (${problem.test_cases.length} tests)`);
        } finally {
          fs.rmSync(tmpDir, { recursive: true, force: true });
        }
      }
    }
  }
  console.log(`\n🎉 All ${totalRuns} reference judge runs passed!`);
}

main();

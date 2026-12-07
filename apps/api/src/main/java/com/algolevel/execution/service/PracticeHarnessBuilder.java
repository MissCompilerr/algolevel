package com.algolevel.execution.service;

import com.algolevel.execution.port.ExecutionLanguage;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Iterator;
import java.util.Map;

public final class PracticeHarnessBuilder {

    private PracticeHarnessBuilder() {}

    public static String encodeStdin(String problemSlug, JsonNode input) {
        if (input == null || input.isNull()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        switch (problemSlug) {
            case "binary-search-exact", "binary-search-lower-bound" -> {
                JsonNode nums = input.get("nums");
                sb.append(nums.size()).append(' ').append(input.get("target").asInt()).append('\n');
                appendArray(sb, nums);
            }
            case "binary-search-rotated-min", "merge-sort-array", "merge-sort-count-inversions" -> {
                JsonNode nums = input.get("nums");
                sb.append(nums.size()).append('\n');
                appendArray(sb, nums);
            }
            case "merge-two-sorted-lists" -> {
                JsonNode left = input.get("left");
                JsonNode right = input.get("right");
                sb.append(left.size()).append(' ').append(right.size()).append('\n');
                appendArray(sb, left);
                appendArray(sb, right);
            }
            case "bfs-level-order-traversal" -> {
                JsonNode adj = input.get("adj");
                sb.append(adj.size()).append(' ').append(input.get("start").asInt()).append('\n');
                appendAdj(sb, adj);
            }
            case "bfs-shortest-path-unweighted" -> {
                JsonNode adj = input.get("adj");
                sb.append(adj.size())
                        .append(' ')
                        .append(input.get("start").asInt())
                        .append(' ')
                        .append(input.get("target").asInt())
                        .append('\n');
                appendAdj(sb, adj);
            }
            case "bfs-rotting-grid" -> {
                JsonNode grid = input.get("grid");
                int rows = grid.size();
                int cols = rows > 0 ? grid.get(0).size() : 0;
                sb.append(rows).append(' ').append(cols).append('\n');
                for (JsonNode row : grid) {
                    appendArray(sb, row);
                }
            }
            default ->
                    throw new IllegalArgumentException("Unsupported problem slug: " + problemSlug);
        }
        return sb.toString();
    }

    public static String formatExpected(JsonNode expected) {
        if (expected == null || expected.isNull()) {
            return "";
        }
        if (expected.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < expected.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(expected.get(i).asText());
            }
            return sb.toString();
        }
        return expected.asText();
    }

    public static String wrap(String problemSlug, ExecutionLanguage language, String userSource) {
        return switch (language) {
            case PYTHON -> wrapPython(problemSlug, userSource);
            case JAVA -> wrapJava(problemSlug, userSource);
            case CPP -> wrapCpp(problemSlug, userSource);
        };
    }

    private static String wrapPython(String slug, String userSource) {
        String runner =
                switch (slug) {
                    case "binary-search-exact" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n, target = int(tokens[0]), int(tokens[1])\n"
                                    + "nums = [int(x) for x in tokens[2:2+n]]\n"
                                    + "print(binary_search(nums, target))\n";
                    case "binary-search-lower-bound" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n, target = int(tokens[0]), int(tokens[1])\n"
                                    + "nums = [int(x) for x in tokens[2:2+n]]\n"
                                    + "print(lower_bound(nums, target))\n";
                    case "binary-search-rotated-min" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n = int(tokens[0])\n"
                                    + "nums = [int(x) for x in tokens[1:1+n]]\n"
                                    + "print(find_min(nums))\n";
                    case "merge-sort-array" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n = int(tokens[0])\n"
                                    + "nums = [int(x) for x in tokens[1:1+n]]\n"
                                    + "print(','.join(map(str, merge_sort(nums))))\n";
                    case "merge-sort-count-inversions" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n = int(tokens[0])\n"
                                    + "nums = [int(x) for x in tokens[1:1+n]]\n"
                                    + "print(count_inversions(nums))\n";
                    case "merge-two-sorted-lists" ->
                            "tokens = sys.stdin.read().split()\n"
                                    + "n, m = int(tokens[0]), int(tokens[1])\n"
                                    + "left = [int(x) for x in tokens[2:2+n]]\n"
                                    + "right = [int(x) for x in tokens[2+n:2+n+m]]\n"
                                    + "print(','.join(map(str, merge_sorted(left, right))))\n";
                    case "bfs-level-order-traversal" ->
                            "tokens = list(map(int, sys.stdin.read().split()))\n"
                                    + "idx = 0\n"
                                    + "n, start = tokens[idx], tokens[idx + 1]; idx += 2\n"
                                    + "adj = {}\n"
                                    + "for _ in range(n):\n"
                                    + "    k, deg = tokens[idx], tokens[idx + 1]; idx += 2\n"
                                    + "    adj[k] = tokens[idx:idx + deg]; idx += deg\n"
                                    + "print(','.join(map(str, bfs(adj, start))))\n";
                    case "bfs-shortest-path-unweighted" ->
                            "tokens = list(map(int, sys.stdin.read().split()))\n"
                                + "idx = 0\n"
                                + "n, start, target = tokens[idx], tokens[idx + 1], tokens[idx +"
                                + " 2]; idx += 3\n"
                                + "adj = {}\n"
                                + "for _ in range(n):\n"
                                + "    k, deg = tokens[idx], tokens[idx + 1]; idx += 2\n"
                                + "    adj[k] = tokens[idx:idx + deg]; idx += deg\n"
                                + "print(shortest_distance(adj, start, target))\n";
                    case "bfs-rotting-grid" ->
                            "tokens = list(map(int, sys.stdin.read().split()))\n"
                                    + "r, c = tokens[0], tokens[1]\n"
                                    + "grid = [tokens[2 + i*c : 2 + (i+1)*c] for i in range(r)]\n"
                                    + "print(oranges_rotting(grid))\n";
                    default -> throw new IllegalArgumentException("Unsupported slug: " + slug);
                };
        return "import sys\nfrom collections import deque\n\n" + userSource + "\n\n" + runner;
    }

    private static String wrapJava(String slug, String userSource) {
        String body =
                switch (slug) {
                    case "binary-search-exact" ->
                            "int n = sc.nextInt(), target = sc.nextInt(); int[] nums = new int[n];"
                                    + " for (int i=0;i<n;i++) nums[i]=sc.nextInt();"
                                    + " System.out.println(Solution.binarySearch(nums, target));";
                    case "binary-search-lower-bound" ->
                            "int n = sc.nextInt(), target = sc.nextInt(); int[] nums = new int[n];"
                                    + " for (int i=0;i<n;i++) nums[i]=sc.nextInt();"
                                    + " System.out.println(Solution.lowerBound(nums, target));";
                    case "binary-search-rotated-min" ->
                            "int n = sc.nextInt(); int[] nums = new int[n];"
                                    + " for (int i=0;i<n;i++) nums[i]=sc.nextInt();"
                                    + " System.out.println(Solution.findMin(nums));";
                    case "merge-sort-array" ->
                            "int n = sc.nextInt(); int[] nums = new int[n];"
                                    + " for (int i=0;i<n;i++) nums[i]=sc.nextInt();"
                                    + " System.out.println(fmtArr(Solution.mergeSort(nums)));";
                    case "merge-sort-count-inversions" ->
                            "int n = sc.nextInt(); int[] nums = new int[n];"
                                    + " for (int i=0;i<n;i++) nums[i]=sc.nextInt();"
                                    + " System.out.println(Solution.countInversions(nums));";
                    case "merge-two-sorted-lists" ->
                            "int n = sc.nextInt(), m = sc.nextInt(); int[] l = new int[n], r = new"
                                    + " int[m]; for (int i=0;i<n;i++) l[i]=sc.nextInt(); for (int"
                                    + " i=0;i<m;i++) r[i]=sc.nextInt();"
                                    + " System.out.println(fmtArr(Solution.mergeSorted(l, r)));";
                    case "bfs-level-order-traversal" ->
                            "int n = sc.nextInt(), start = sc.nextInt(); Map<Integer,"
                                + " List<Integer>> adj = new HashMap<>(); for (int i=0;i<n;i++) {"
                                + " int k=sc.nextInt(), deg=sc.nextInt(); List<Integer> nb = new"
                                + " ArrayList<>(); for (int j=0;j<deg;j++) nb.add(sc.nextInt());"
                                + " adj.put(k, nb); } System.out.println(fmtList(Solution.bfs(adj,"
                                + " start)));";
                    case "bfs-shortest-path-unweighted" ->
                            "int n = sc.nextInt(), start = sc.nextInt(), target = sc.nextInt();"
                                + " Map<Integer, List<Integer>> adj = new HashMap<>(); for (int"
                                + " i=0;i<n;i++) { int k=sc.nextInt(), deg=sc.nextInt();"
                                + " List<Integer> nb = new ArrayList<>(); for (int j=0;j<deg;j++)"
                                + " nb.add(sc.nextInt()); adj.put(k, nb); }"
                                + " System.out.println(Solution.shortestDistance(adj, start,"
                                + " target));";
                    case "bfs-rotting-grid" ->
                            "int r = sc.nextInt(), c = sc.nextInt(); int[][] g = new int[r][c]; for"
                                + " (int i=0;i<r;i++) for (int j=0;j<c;j++) g[i][j]=sc.nextInt();"
                                + " System.out.println(Solution.orangesRotting(g));";
                    default -> throw new IllegalArgumentException("Unsupported slug: " + slug);
                };

        String sanitizedUser = userSource.replace("public class Solution", "class Solution");
        return "import java.util.*;\n\n"
                + "public class Main {\n"
                + "  static String fmtArr(int[] a) { StringBuilder sb = new StringBuilder(); for"
                + " (int i=0;i<a.length;i++){ if(i>0) sb.append(\",\"); sb.append(a[i]); }"
                + " return sb.toString(); }\n"
                + "  static String fmtList(List<Integer> a) { StringBuilder sb = new"
                + " StringBuilder(); for (int i=0;i<a.size();i++){ if(i>0) sb.append(\",\");"
                + " sb.append(a.get(i)); } return sb.toString(); }\n"
                + "  public static void main(String[] args) {\n"
                + "    Scanner sc = new Scanner(System.in);\n"
                + "    "
                + body
                + "\n  }\n}\n\n"
                + sanitizedUser;
    }

    private static String wrapCpp(String slug, String userSource) {
        String body =
                switch (slug) {
                    case "binary-search-exact" ->
                            "int n, target; std::cin >> n >> target; std::vector<int> nums(n);"
                                    + " for (int i=0;i<n;i++) std::cin >> nums[i];"
                                    + " std::cout << binarySearch(nums, target) << \"\\n\";";
                    case "binary-search-lower-bound" ->
                            "int n, target; std::cin >> n >> target; std::vector<int> nums(n);"
                                    + " for (int i=0;i<n;i++) std::cin >> nums[i];"
                                    + " std::cout << lowerBound(nums, target) << \"\\n\";";
                    case "binary-search-rotated-min" ->
                            "int n; std::cin >> n; std::vector<int> nums(n);"
                                    + " for (int i=0;i<n;i++) std::cin >> nums[i];"
                                    + " std::cout << findMin(nums) << \"\\n\";";
                    case "merge-sort-array" ->
                            "int n; std::cin >> n; std::vector<int> nums(n);"
                                    + " for (int i=0;i<n;i++) std::cin >> nums[i];"
                                    + " printVec(mergeSort(nums));";
                    case "merge-sort-count-inversions" ->
                            "int n; std::cin >> n; std::vector<int> nums(n);"
                                    + " for (int i=0;i<n;i++) std::cin >> nums[i];"
                                    + " std::cout << countInversions(nums) << \"\\n\";";
                    case "merge-two-sorted-lists" ->
                            "int n, m; std::cin >> n >> m; std::vector<int> l(n), r(m);"
                                    + " for (int i=0;i<n;i++) std::cin >> l[i];"
                                    + " for (int i=0;i<m;i++) std::cin >> r[i];"
                                    + " printVec(mergeSorted(l, r));";
                    case "bfs-level-order-traversal" ->
                            "int n, start; std::cin >> n >> start; std::unordered_map<int,"
                                    + " std::vector<int>> adj; for (int i=0;i<n;i++){ int k, deg;"
                                    + " std::cin >> k >> deg; std::vector<int> nb(deg); for (int"
                                    + " j=0;j<deg;j++) std::cin >> nb[j]; adj[k]=std::move(nb); }"
                                    + " printVec(bfs(adj, start));";
                    case "bfs-shortest-path-unweighted" ->
                            "int n, start, target; std::cin >> n >> start >> target;"
                                + " std::unordered_map<int, std::vector<int>> adj; for (int"
                                + " i=0;i<n;i++){ int k, deg; std::cin >> k >> deg;"
                                + " std::vector<int> nb(deg); for (int j=0;j<deg;j++) std::cin >>"
                                + " nb[j]; adj[k]=std::move(nb); } std::cout <<"
                                + " shortestDistance(adj, start, target) << \"\\n"
                                + "\";";
                    case "bfs-rotting-grid" ->
                            "int r, c; std::cin >> r >> c; std::vector<std::vector<int>> g(r,"
                                    + " std::vector<int>(c)); for (int i=0;i<r;i++) for (int"
                                    + " j=0;j<c;j++) std::cin >> g[i][j]; std::cout <<"
                                    + " orangesRotting(g) << \"\\n"
                                    + "\";";
                    default -> throw new IllegalArgumentException("Unsupported slug: " + slug);
                };

        return "#include <iostream>\n"
                + "#include <vector>\n"
                + "#include <unordered_map>\n"
                + "#include <unordered_set>\n"
                + "#include <queue>\n"
                + "#include <algorithm>\n"
                + "#include <string>\n"
                + "#include <utility>\n\n"
                + userSource
                + "\n\n"
                + "static void printVec(const std::vector<int>& v) { for (size_t"
                + " i=0;i<v.size();i++){ if(i>0) std::cout<<\",\"; std::cout<<v[i]; }"
                + " std::cout<<\"\\n"
                + "\"; }\n"
                + "int main() {\n"
                + "  "
                + body
                + "\n  return 0;\n}\n";
    }

    private static void appendArray(StringBuilder sb, JsonNode arr) {
        for (int i = 0; i < arr.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(arr.get(i).asText());
        }
        sb.append('\n');
    }

    private static void appendAdj(StringBuilder sb, JsonNode adj) {
        Iterator<Map.Entry<String, JsonNode>> fields = adj.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode nbrs = entry.getValue();
            sb.append(entry.getKey()).append(' ').append(nbrs.size());
            for (JsonNode nb : nbrs) {
                sb.append(' ').append(nb.asText());
            }
            sb.append('\n');
        }
    }
}

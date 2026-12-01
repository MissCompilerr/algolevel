import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
process.env.NEXT_IGNORE_INCORRECT_LOCKFILE = "1";

/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  poweredByHeader: false,
  // Use standalone output in Linux/Docker/CI; Windows symlinks in pnpm standalone require elevated privileges
  output:
    process.env.NEXT_OUTPUT_STANDALONE === "1" || process.platform !== "win32"
      ? "standalone"
      : undefined,
  outputFileTracingRoot: path.join(__dirname, "../../"),
};

export default nextConfig;

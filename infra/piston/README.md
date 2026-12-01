# Piston Sandbox Runtime Setup

This directory contains scripts to install and pin language runtimes inside the local Piston container (`algolevel-piston`).

## Pinned Versions (Upstream Package Index Verified)

Checked against Piston's official package index (`https://emkc.org/api/v2/piston/runtimes`):

| Language      | Pinned Version | Notes                                                                                                                       |
| ------------- | -------------- | --------------------------------------------------------------------------------------------------------------------------- |
| **Python**    | `3.10.0`       | Upgraded from spike's `3.9.4`; supports `match`/`case` structural pattern matching and `X \| Y` union types.                |
| **Java**      | `15.0.2`       | Latest OpenJDK package published in Piston's official upstream index (supports text blocks and `--enable-preview` records). |
| **C++ (GCC)** | `10.2.0`       | Supports C++20.                                                                                                             |

> You can override any pinned version via `PISTON_PYTHON_VERSION`, `PISTON_JAVA_VERSION`, or `PISTON_GCC_VERSION`.

## Installation

- **Linux / macOS / WSL2**:
  ```bash
  ./infra/piston/install-runtimes.sh
  ```
- **Windows PowerShell**:
  ```powershell
  ./infra/piston/install-runtimes.ps1
  ```

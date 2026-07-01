# Agent Guidelines for the Files App

This document outlines the rules and conventions that all AI agents should follow when contributing to the `Files` module in the Android open source project.

## Commit Message Format

*   **Format**: All patches must strictly adhere to the [Conventional Commits v1.0.0](https://www.conventionalcommits.org/en/v1.0.0) specification.
*   **Prefix**: Use structural types (e.g., `feat:`, `fix:`, `docs:`, `style:`, `refactor:`, `perf:`, `test:`, `chore:`). You may include an optional scope, for example: `feat(ui): add new file view`.
*   **Length**: The subject line must be wrapped at 72 characters.
*   **Footers**: All commits must include the following footers:
    *   `Bug: <bug_id>` or `Bug: N/A`
    *   `Test: <test_instructions>`
    *   `Flag: <flag_declaration>` (e.g., `Flag: EXEMPT`, `Flag: NONE`, or a specific flag)

## Testing Guidelines

*   **Test Coverage**: All patches and code changes should aim to include tests or increase test coverage.
*   **Running Tests**:
    *   The primary test suite is `FilesAppTests`.
    *   Tests can be run using the `atest` tool, e.g., `atest FilesAppTests`.
    *   This is enforced by our `TEST_MAPPING` file for presubmit checks.

## Build and Execution

*   **Build Tool**: The module should be built using the standard Android build system. The primary app target is `FilesApp`.
*   **Command**: Ensure you have lunched an appropriate target and then build the application via the standard build process (e.g., `m FilesApp`).

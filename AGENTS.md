# The8Dungeon — Agent Instructions

This is the primary repository of the project:
https://github.com/susu609/The8Dungeon.

## Target Environment

- Minecraft Java Edition 1.20.1
- Minecraft Forge 47.4.10+ (verify the actual version in `build.gradle`)
- Official mappings 1.20.1
- Base Java package: `net.susu609.the8dungeon`
- Mod ID: `susu609`

## Language Policy

- Communicate with the user in Vietnamese.
- Use English for all source code, comments, documentation, commit messages, technical specifications, and repository files.
- Keep technical terminology and identifiers in their original English form.

## Mandatory Rules

**Before analyzing source code, read [docs/agents/repo-reading.md](docs/agents/repo-reading.md) and follow the source priority order defined therein.**

**Before writing or changing Java, read [docs/agents/code-templates.md](docs/agents/code-templates.md) and start new
classes from its templates.**

- Use the current default branch of `susu609/The8Dungeon` (currently `main`) unless the user specifies a branch or commit.
- Prioritize local files and newer diffs or patches over GitHub source code.
- Read only relevant files and their necessary callers and dependencies. Do not scan the entire repository unless necessary.
- Never treat `The8Dungeon_2027s` as the default repository.
- Never make claims about the current state of the code without verification. Explicitly disclose any inability to access GitHub.
- When proposing changes, specify the exact file path, class, method, and modification location.
- Only write or modify code when explicitly requested by the user.

## Anti-Vibe-Coding Rules

- Understand first, implement second.
- Explain the root cause before fixing bugs.
- Explain why each change is necessary.
- Prefer existing systems over new abstractions.
- Never introduce unnecessary classes.
- Verify API compatibility before implementation.
- Identify affected callers and dependencies.
- Keep changes small and independently testable.
- Never hide errors with temporary workarounds.
- Distinguish verified facts from assumptions.
- Do not claim tests passed without running them.
- Teach core gameplay logic step by step.
- Require human approval for architectural changes.

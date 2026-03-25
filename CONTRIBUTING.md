# Contributing

Thanks for your interest in contributing to this project.

## Quick Start

1. Fork the repository and clone your fork.
2. Build locally:

```bash
mvn clean package
```

3. Run tests before opening a PR:

```bash
mvn clean verify
```

## Development Workflow

1. Create a branch from `main`.
2. Keep changes focused and small.
3. Add or update tests when behavior changes.
4. Update docs (`README.md`, `USAGE.md`) when needed.

## Configuration for Local Development

This repository is safe-by-default.

- Defaults use local placeholder endpoints.
- Default import mode is dry-run.

To use real endpoints, copy:

- `application-local-example.properties` -> `application-local.properties`

Then adjust local values. Local override files are ignored by Git.

## Coding and Testing

- Follow existing code style and naming conventions.
- Write clear documentation
- Ensure `mvn clean verify` passes before submitting.

## Commit and PR Guidelines

- Write clear commit messages (imperative mood).
- Describe what changed and why.
- Mention tests run locally.
- Link related issues when applicable.

## Pull Request Checklist

- [ ] Build succeeds (`mvn clean package`)
- [ ] Tests succeed (`mvn clean verify`)
- [ ] Docs updated if behavior/config changed
- [ ] No secrets or private endpoints committed

## Reporting Issues

Use GitHub Issues with steps to reproduce, expected behavior, and actual behavior.

## Code of Conduct

By participating, you agree to follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

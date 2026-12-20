# Athena Skills

I keep reusable instructions for Athena in `.agents/skills/`. Each skill lives in its own directory and uses `SKILL.md` as its entry point:

```text
.agents/skills/
└── skill-name/
    └── SKILL.md
```

I add a skill when it gives Athena a repeatable capability or decision procedure. I keep durable personal knowledge in Cerebrum, executable integrations in Lucian, and communication follow-up rules in Corvus. A skill can reference those components, but it does not replace them.

I include the skill's purpose, when to use it, required inputs, steps, safety boundaries and expected output. I keep skills focused, AI-agnostic where practical, and free of credentials or private personal records. When I adapt an external skill, I record its source and license in the skill.

## Development

- [Karpathy Guidelines](./karpathy-guidelines/SKILL.md) - apply before coding, code review, or refactoring: surface assumptions, keep changes simple and surgical, and define verifiable success criteria.

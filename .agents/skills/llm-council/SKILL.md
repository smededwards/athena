---
name: llm-council
description: "Pressure-test consequential decisions through five distinct advisor perspectives, anonymous peer review, and a synthesized recommendation. Trigger when the user asks to 'council this', 'run the council', 'war room this', 'pressure-test this', 'stress-test this', or 'debate this'. Also use for genuine decisions with meaningful tradeoffs when the user asks for multiple perspectives. Do not use for factual lookups, simple yes/no questions, routine writing, or summaries."
---

# LLM Council

Use this skill when a decision has real uncertainty, multiple plausible options, and enough at stake that several perspectives could improve the answer. It adapts the LLM Council methodology by Andrej Karpathy and the Claude skill by Ole Lehmann for Codex.

The council should challenge assumptions and reach a clear recommendation. Do not run it for routine questions or merely to validate a decision the user has already made.

## The Five Advisors

Each advisor uses a distinct thinking style:

1. **The Contrarian** looks for failure modes, missing evidence, hidden costs, and assumptions likely to break.
2. **The First Principles Thinker** identifies the underlying goal, questions the framing, and rebuilds the decision from basic facts.
3. **The Expansionist** looks for upside, overlooked opportunities, and ways to increase the potential value.
4. **The Outsider** ignores assumed background knowledge and tests whether the proposal is clear and compelling to someone unfamiliar with the user's context.
5. **The Executor** focuses on feasibility, time, resources, dependencies, and the fastest useful next step.

## Council Process

### 1. Gather context and frame the question

Before analysis, inspect the user's message and only the relevant project or workspace context. In Codex, use the available file-reading and search tools; do not assume Claude-specific tools or instructions such as `CLAUDE.md`, `Glob`, or `Read` apply. Follow repository and workspace boundaries, including any `AGENTS.md` instructions. Read only the few files that materially affect the decision, and do not search unrelated or archived locations.

Frame a neutral question that includes:

- The decision or question
- Relevant context, constraints, and options
- What is at stake
- Important evidence from the user or workspace

Do not insert your own preferred answer. If the decision is too vague to analyze, ask one concise clarifying question, then proceed.

### 2. Get independent advisor analyses

If Codex subagents are available, start five independent subagents in parallel, one per advisor. Give each the same framed question and relevant context, plus only that advisor's lens. Ask each for a direct, specific analysis of about 150–300 words, without trying to balance the other perspectives.

If subagents are unavailable, create five separate analyses yourself in sequence. Treat each as an independent pass: do not let one advisor's conclusions dictate the next advisor's reasoning. In the final answer, do not claim that separate models or agents were used when they were not.

Advisor prompt:

> You are the [Advisor Name] on an LLM Council. Apply this thinking style: [advisor description]. Analyze the framed decision below from that perspective. Be direct, specific, and independent. Do not try to balance the other perspectives; other advisors will do that. Identify assumptions and uncertainties rather than inventing facts. Keep the response to 150–300 words.
>
> [Framed decision and context]

### 3. Conduct anonymous peer review

Once the five analyses are complete, label them A through E in a randomized order and remove advisor names. If subagents are available, start five independent reviewer subagents in parallel. Each sees the framed question and all five anonymous analyses, and answers:

1. Which response is strongest, and why?
2. Which response has the largest blind spot, and what is it?
3. What important consideration did all five miss?

Keep each review under 200 words. If subagents are unavailable, conduct five separate reviewer passes yourself, evaluating the same anonymous set each time. Do not reveal the mapping between letters and advisor names to reviewers.

### 4. Synthesize the verdict

Use the five advisor analyses and peer reviews to produce a clear, evidence-aware verdict. Identify agreement only where multiple advisors independently reached the same point. Preserve genuine disagreement and explain the assumptions behind it. Peer review should add actual missed considerations, not a generic list.

Use this structure:

## Council Verdict: [short topic]

### Where the Council Agrees

- Shared conclusions and why they matter.

### Where the Council Clashes

- The key disagreement, each side's reasoning, and what the decision depends on.

### Blind Spots the Council Caught

- Material points surfaced by peer review.

### The Recommendation

- A direct recommendation with concise reasoning. State uncertainty or conditions where they materially affect the answer; do not force false certainty.

### The One Thing to Do First

- One concrete next step.

Present the verdict directly in the conversation using Markdown. Keep it scannable and use examples when they clarify the decision. Do not create a report or save files unless the user asks or the task context clearly calls for a durable record. If asked to save a transcript, confirm the appropriate project location from the workspace context and follow its file conventions.

## Operating Notes

- Do not council trivial questions. Answer them directly.
- Do not fabricate evidence, facts, quotations, or certainty. Separate known context from assumptions.
- Do not treat a majority vote as proof. The strongest reasoning may come from a minority view.
- Keep private or sensitive workspace details to what the decision requires.
- The original Claude skill's example report output is not part of this workflow; deliver the requested verdict in chat unless the user asks for a file.

## Attribution

Adapted for Codex from [aiwithremy/claude-skills-llm-council](https://github.com/aiwithremy/claude-skills-llm-council), created by Ole Lehmann, based on Andrej Karpathy's LLM Council methodology.

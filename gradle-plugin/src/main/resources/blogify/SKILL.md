---
name: blogify
description: Author story-first engineering blogs with architecture diagrams, micro-snippets, and version snapshots.
---

# Blogify Technical Blog Authoring Skill

When authoring articles for Blogify, always create a leaf bundle at:
`blogs/<topic-slug>/index.md`

## Authoring Confirmation
- Unless the user explicitly asks to skip confirmation, do not draft the blog until the user confirms both:
  1. The intention: the problem, goal, or message the blog should accomplish.
  2. The proposed title.
- If either is missing, propose or clarify it and ask the user to confirm. Wait for confirmation before writing.
- Infer the intended audience from the confirmed intention and keep that audience in mind when choosing terminology, context, and technical depth.

## Title Rules
- **Length**: Must be short: strictly 6 to 8 words.
- **Convey the Problem**: Must directly state or highlight the concrete engineering problem / failure mode being solved (e.g., "Preventing Duplicate Charges Under High Network Latency", "Handling Out-of-Memory Errors in Spring Batch", "Eliminating Connection Pool Exhaustion Under Spike Load").
- **Avoid Fluff**: Never use generic or vague titles like "How We Built X", "Introduction to Y", or lengthy academic descriptions.

## Story-First Structure
1. **Problem**: Clear pain point or failure mode before this solution.
2. **Insight**: The non-obvious architecture pattern or design choice solving it.
3. **Diagram**: Mermaid sequence or flowchart visualizing component interactions.
4. **Micro-Snippets**: Focused 5-15 line code snippets illustrating the core trick.
5. **Takeaways**: 2-4 actionable lessons for system designers.
6. **Version Metadata**: Explicit git commit snapshot and release version to prevent documentation drift.

## Generated Blog Review
- After generation, review the rendered blog against the confirmed intention and title, and the audience inferred from the intention.
- Check that the content fulfills the intention, matches the title, and uses appropriate context, language, and technical depth for the audience.
- If it falls short, identify and make concrete improvements, regenerate, and review again. Repeat this review/improvement cycle up to two additional times if needed, then conclude with whether it is suitable.

## Workflow Rules: Generate vs Publish
- **Generate Only**: When asked to generate blogs or write content, ONLY run `./gradlew generateBlog` (or `./gradlew :<module>:generateBlog`).
- **Do NOT Publish Automatically**: NEVER run `./gradlew publishBlog` unless the user explicitly requests to publish or deploy to GitHub Pages. The user must review the generated blog first.

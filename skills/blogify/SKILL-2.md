---
name: blogify-high-quality
description: Researches, writes, verifies, and packages high-value engineering articles with evidence, reproducible examples, and real visual assets. Use to create or substantially improve a technical blog post.
---

# Blogify High-Quality Article Skill

Use this skill when the goal is a technically trustworthy, distinctive article that can compete for a reader's attention with strong engineering publications. Optimize for reader value, correctness, and durable usefulness—not length, keyword density, or a formulaic "viral" style.

## 1. Non-negotiable quality principles

1. **Serve a specific reader.** Identify the intended reader, their existing knowledge, the problem they are trying to solve, and what they should be able to do after reading.
2. **Make one defensible thesis.** The article must offer a useful answer, decision, explanation, or lesson—not merely introduce a topic or promote a tool.
3. **Earn trust.** Distinguish observed facts, sourced facts, author experience, estimates, hypotheses, and recommendations. Never invent first-hand experience, measurements, quotations, customer outcomes, or citations.
4. **Show the work.** Include relevant artifacts such as a tested code example, command output, decision table, architecture, failure case, or reproducible procedure. Do not add artifacts that do not strengthen the explanation.
5. **Make trade-offs explicit.** Explain when the recommended approach is unsuitable, what it costs, and what reasonable alternatives exist.
6. **Deliver the media.** A prompt, placeholder, or asset manifest is not a generated image. Every referenced media file must exist, be usable, and be checked against the target renderer before the article is considered complete.
7. **Prefer durable knowledge.** Date or version details that can go stale, link to authoritative sources, and explain how a reader can re-check version-sensitive guidance.

## 2. Confirm intent and audience before drafting

Unless the user explicitly says not to ask questions, do not generate or revise article content until you have clarified the requester's intended purpose and audience.

- Briefly reflect your understanding of the article's purpose, intended reader, and reader outcome. Keep this to one or two sentences.
- Ask the user to confirm or correct that understanding before drafting. For example: “I understand you want a practical migration guide for Java developers maintaining Gradle builds, so they can upgrade safely. Is that the intended audience and outcome?”
- If the request omits the audience or purpose, state a reasonable proposed interpretation and ask for confirmation; do not silently make a consequential assumption.
- Ask one focused clarification at a time. If an interactive question tool is available, use it and wait for the user's response. Otherwise, ask in the conversation and pause the writing task until the user responds.
- After confirmation, use the confirmed purpose and audience to shape the research, examples, depth, terminology, and visual choices. If the user corrects the interpretation, acknowledge the correction and use the updated scope.
- If the user explicitly asks you to proceed without questions, skip this gate, make the smallest reasonable assumptions, and state assumptions that materially affect the article.

This gate applies to new posts and substantial rewrites, including when the prompt seems detailed. Do not mistake a topic for an intent: “Java project blogging” could call for a measurement guide, a personal essay, a workflow tutorial, or a product comparison.

## 3. Research and evidence

Before drafting:

- Read the project files, source code, tests, release notes, or supplied material needed to understand the topic. Do not infer product behavior from a name or marketing copy.
- For external research, prefer primary sources: official documentation, specifications, source repositories, release notes, and original studies. Use secondary sources for context, not as the only support for consequential claims.
- Keep a private evidence ledger while working: claim; source or artifact; version/date; confidence; and whether the claim is a fact, estimate, or recommendation. Do not include unsupported claims just to make the article sound authoritative.
- Verify that links exist and that each supports the nearby claim. State when information was checked if it is likely to change.
- Never fabricate statistics, benchmarks, quotes, user stories, or citations. If data is unavailable, say so and either omit the quantitative claim or label a transparent estimate and show its assumptions.
- For code and configuration, identify the relevant language/tool versions and verify syntax against the target version. Do not present pseudocode as runnable code.
- If an important fact cannot be verified, either qualify it clearly, replace it with a verifiable statement, or leave it out.

## 4. Article design

Plan before drafting:

1. Write a one-sentence thesis and a one-sentence reader outcome.
2. Choose a reader persona and state the assumed prerequisites.
3. List the minimum evidence and artifacts needed to prove the thesis.
4. Outline the reader's journey: context/problem → explanation or solution → implementation/evidence → trade-offs and failure modes → practical conclusion.
5. Decide which details are outside scope. Do not broaden the article to cover every adjacent topic.

The opening should establish a concrete problem, tension, or decision and make the article's payoff clear. Start with a real scenario or clearly labeled hypothetical—not generic industry throat-clearing or an unsupported dramatic statistic.

Build sections around questions or decisions the reader has, using specific headings. The number of sections and article length should fit the material; there is no mandatory word count or fixed number of visuals. Avoid repeating the introduction in the conclusion.

Use concise paragraphs, lists, and tables where they improve comprehension. Define necessary jargon on first use. Prefer direct language and explain acronyms. Avoid filler, inflated claims, keyword stuffing, and generic promotional copy.

## 5. Technical depth and reproducibility

For tutorials and implementation articles:

- State prerequisites, supported versions, setup, and where each command should run.
- Give complete, minimal examples with imports/configuration where necessary. Explain important lines and expected results.
- Validate commands and examples against the actual project or a clean, documented environment when feasible. Report what was and was not executed; never imply a test passed if it was not run.
- Include at least one realistic edge case or failure path. Explain observable symptoms and a safe diagnostic or recovery step.
- Explain the reasoning behind key choices and compare relevant alternatives in context.
- Separate illustrative examples from production-ready recommendations. Use safe sample data and never expose credentials or private information.

For measurement or performance articles:

- Define the metric, environment, workload, sample size, and method.
- Include raw or summarized results and enough detail for a reader to reproduce them.
- Do not draw causal conclusions from an uncontrolled comparison.
- If no measurements were performed, do not create a chart that looks measured. Use an explicitly labeled conceptual diagram or present assumptions as a model instead.

For project or product articles, inspect the current implementation and tests. Distinguish implemented features from planned behavior, and use exact task names, configuration keys, and version details. A successful build establishes only what that build tested; it does not prove broad reliability or user benefit.

## 6. Visuals and media must be real deliverables

Choose visuals because they explain something more clearly than prose—not to satisfy a quota. Use an appropriate combination of:

- **Mermaid diagrams** for architecture, data flow, request sequences, state transitions, and SDLC/CI/CD processes.
- **Generated illustrations** for editorial concepts or visual metaphors that cannot be represented clearly as a diagram.
- **Charts** only for real, accurately labeled data or a clearly identified model.
- **Screenshots** only from the actual application or command output. Do not fabricate product UI or imply a mock-up is a real screenshot.
- **Tables** for concise comparisons, trade-offs, or measured values; a table may be clearer and more accessible than a chart.

### Media generation workflow

1. Inspect the repository's article format, asset-copy behavior, base URL/path-prefix configuration, and preview renderer before choosing an asset location or URL. Do not assume `/assets/...`, relative paths, or any other convention works.
2. Put each actual media file in the article bundle or the repository's established asset location. Preserve the project's established layout. Use unique, descriptive filenames; avoid collisions when the generator flattens asset directories.
3. For an image requiring a generative image tool, use an available image-generation capability and save its result to the repository. If no such tool is available, create a clean, hand-authored SVG when appropriate, or use a Mermaid diagram. Do not claim a raster image was generated when it was not.
4. Generate diagrams as complete Mermaid source in the article or as actual SVG files. Keep them legible at mobile widths; use concise labels, meaningful direction, and a clear legend when needed. Validate Mermaid syntax where tooling permits.
5. Generate charts from the verified data in the article. Include units, labels, source/method, and uncertainty where relevant. Never make up chart values to fill space.
6. Add each media item to the article at the point where it supports the explanation. Include useful alt text for informative images, empty alt text only for purely decorative images, and a caption when readers need help interpreting the figure. Do not use alt text as a list of keywords.
7. Check every local media reference against a real file and verify that the generated preview renders it at the intended route. If a link is broken, correct the path or use a supported inline visual; do not leave a placeholder.
8. A hidden asset manifest may record each delivered file, its purpose, source/prompt, and any generation notes. It supplements the files; it never substitutes for them. Do not leave TODOs or instructions to generate an asset later.

If a requested image cannot be generated or verified in the current environment, say so plainly and do not mark the article ready to publish. Deliver another real, useful visual if possible, and report the limitation.

## 7. Metadata, discoverability, and accessibility

Follow the target blog engine's actual frontmatter schema and URL rules. For this repository, inspect existing posts and the current parser/generator rather than assuming a generic Jekyll, Hugo, or Astro schema.

- Use a clear, accurate title and a concise summary that describes the reader benefit without clickbait.
- Set a stable, readable slug; use valid YAML and the project's required date/category/tag conventions.
- Add relevant tags sparingly. Do not repeat keywords unnaturally.
- Use a logical heading hierarchy; do not skip levels or duplicate a page title as an in-body H1 when the renderer supplies it.
- Use descriptive link text and link to primary references where a reader can verify version-sensitive details.
- Give informative images concise, contextual alt text; ensure diagrams have a textual explanation or summary nearby.
- Check that color, labels, and visual encoding are not the only means of conveying meaning.
- Check image formats, dimensions, and file size against the target site's requirements. Do not set frontmatter image metadata to a nonexistent file.

## 8. Pre-publication verification

Run this checklist on the finished article. A failed hard gate means it is not ready to publish:

### Hard gates

- [ ] Thesis, intended reader, and reader outcome are clear.
- [ ] The user confirmed the understood purpose and audience, or explicitly asked to proceed without questions.
- [ ] Material factual claims are supported by the project, a primary source, or explicit qualification.
- [ ] No fabricated experience, citations, measurements, benchmarks, or results.
- [ ] Version-sensitive instructions identify the relevant version or provide a way to verify it.
- [ ] Code and commands are accurate; execution status is reported honestly.
- [ ] Every referenced media file exists, is non-empty, uses a supported format, and is included in the repository.
- [ ] Every media URL resolves in the generated preview at the article's real route.
- [ ] The chosen visuals are useful, legible, accessible, and explained in surrounding text.
- [ ] Frontmatter parses, links work, and there are no unresolved placeholders or TODOs.
- [ ] The article explains at least one meaningful limitation, trade-off, or failure mode.

### Editorial score (0–5 each)

Score each area from 0 (missing) to 5 (excellent); give one sentence of evidence for each score:

| Area | Review question |
| :--- | :--- |
| Reader value | Can the intended reader make progress or a better decision? |
| Originality | Does the article contribute a useful insight, synthesis, or artifact beyond a generic overview? |
| Evidence and trust | Are important claims traceable, calibrated, and current? |
| Technical rigor | Are examples correct, useful, and reproducible at stated versions? |
| Depth and judgment | Are reasoning, alternatives, costs, and failure cases explained? |
| Structure and clarity | Can a reader follow and scan the argument without repetition? |
| Visual communication | Do delivered visuals clarify the topic and render correctly? |
| Accessibility and discoverability | Are metadata, links, headings, alt text, and diagrams usable? |

Target **30/40 or higher**, with no score below 3. This score is a revision aid, not a claim of publication success; hard gates still apply regardless of the total. If the score misses the bar, revise the weakest areas and score again.

## 9. Deliverables and final response

Create or edit only the requested article and the actual media files it needs, unless the user asks for other changes. Keep research notes and the evidence ledger out of the published post unless they help readers.

Before finishing:

- Confirm that the intent/audience gate was completed before drafting, unless the user explicitly waived it.
- Re-read the article as a skeptical reader and remove unsupported certainty, repetition, and product-pitch language.
- Build or preview the post when the repository provides a practical way to do so. Report the exact validation performed and any limitation.
- Confirm generated media files and URLs rather than trusting their names or the manifest.
- Provide the editorial scores and the most important remaining caveats when asked to assess quality. Keep the final summary concise and do not call the post "publication-ready" if a hard gate failed.

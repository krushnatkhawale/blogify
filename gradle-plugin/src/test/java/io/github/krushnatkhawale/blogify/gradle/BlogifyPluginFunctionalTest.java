package io.github.krushnatkhawale.blogify.gradle;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlogifyPluginFunctionalTest {

    @TempDir
    Path testProjectDir;

    @Test
    void testGenerateBlogTaskExecutionDefaultGitHubPages() throws IOException {
        // settings.gradle
        Files.writeString(testProjectDir.resolve("settings.gradle"), "rootProject.name = 'test-app'");

        // build.gradle
        String buildScript = """
                plugins {
                    id 'java'
                    id 'io.github.krushnatkhawale.blogify'
                }

                blogify {
                    siteTitle = 'Test Tech Blog'
                }
                """;
        Files.writeString(testProjectDir.resolve("build.gradle"), buildScript);

        // Java source with @BlogPost
        Path srcDir = testProjectDir.resolve("src/main/java/com/example");
        Files.createDirectories(srcDir);

        String sampleSource = """
                package com.example;

                import io.github.krushnatkhawale.blogify.core.annotation.BlogPost;
                import io.github.krushnatkhawale.blogify.core.annotation.BlogSection;
                import io.github.krushnatkhawale.blogify.core.annotation.BlogCodeBlock;

                /**
                 * Microservices routing architecture description.
                 */
                @BlogPost(
                    title = "Microservices Routing Architecture",
                    slug = "microservices-routing-architecture",
                    author = "System Architect",
                    date = "2026-11-21",
                    tags = {"architecture", "routing"}
                )
                public class GatewayService {

                    @BlogSection(heading = "Routing Logic")
                    @BlogCodeBlock(description = "Route evaluation")
                    public String routeRequest(String path) {
                        return "upstream: " + path;
                    }
                }
                """;
        Files.writeString(srcDir.resolve("GatewayService.java"), sampleSource);

        BuildResult result = GradleRunner.create()
                .withProjectDir(testProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("generateBlog", "--stacktrace")
                .build();

        Path outputDir = testProjectDir.resolve("build/blog");
        Path generatedConfig = outputDir.resolve("_config.yml");
        Path generatedIndex = outputDir.resolve("index.md");
        Path generatedPost = outputDir.resolve("_posts/2026-11-21-microservices-routing-architecture.md");
        Path previewIndex = outputDir.resolve("preview/index.html");

        assertTrue(Files.exists(generatedConfig), "_config.yml should exist: " + generatedConfig);
        assertTrue(Files.exists(generatedIndex), "index.md should exist: " + generatedIndex);
        assertTrue(Files.exists(generatedPost), "_posts/ post Markdown file should exist: " + generatedPost);
        assertTrue(Files.exists(previewIndex), "preview/index.html should exist: " + previewIndex);

        String postContent = Files.readString(generatedPost);
        assertTrue(postContent.contains("layout: post"));
        assertTrue(postContent.contains("title: \"Microservices Routing Architecture\""));
        assertTrue(postContent.contains("## Routing Logic"));
        assertTrue(postContent.contains("```java"));

        String configContent = Files.readString(generatedConfig);
        assertTrue(configContent.contains("theme: minima"));
        assertTrue(configContent.contains("Test Tech Blog"));

        // Also test previewBlog with --no-wait option
        BuildResult previewResult = GradleRunner.create()
                .withProjectDir(testProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("previewBlog", "--no-wait", "--port", "9191")
                .build();

        assertTrue(previewResult.getOutput().contains("Blogify Local Preview Server"));
        assertTrue(previewResult.getOutput().contains("http://localhost:9191/"));
    }

    @Test
    void testPreviewPromptsForMultipleBlogsAndSkipsPromptForOne() throws IOException {
        Path selectionProjectDir = testProjectDir.resolve("preview-selection-app");
        Files.createDirectories(selectionProjectDir);
        Files.writeString(selectionProjectDir.resolve("settings.gradle"),
                "rootProject.name = 'preview-selection-app'");
        Files.writeString(selectionProjectDir.resolve("build.gradle"), """
                plugins {
                    id 'java'
                    id 'io.github.krushnatkhawale.blogify'
                }

                version = '1.0.0'
                blogify {
                    siteTitle = 'Preview Selection Blog'
                }
                """);

        Path alphaBlog = selectionProjectDir.resolve("blogs/alpha");
        Path betaBlog = selectionProjectDir.resolve("blogs/beta");
        Files.createDirectories(alphaBlog);
        Files.createDirectories(betaBlog);
        Files.writeString(alphaBlog.resolve("index.md"), """
                ---
                title: "Alpha Guide"
                slug: "alpha-guide"
                ---
                Alpha guide content.
                """);
        Files.writeString(betaBlog.resolve("index.md"), """
                ---
                title: "Beta Guide"
                slug: "beta-guide"
                ---
                Beta guide content.
                """);

        BuildResult defaultPreview = GradleRunner.create()
                .withProjectDir(selectionProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("previewBlog", "--no-wait", "--port", "9193")
                .buildAndFail();
        assertTrue(defaultPreview.getOutput().contains("Select a blog to preview:"));
        assertTrue(defaultPreview.getOutput().contains("1. Alpha Guide"));
        assertTrue(defaultPreview.getOutput().contains("2. Beta Guide"));
        assertTrue(defaultPreview.getOutput().contains("No selection received from the console."));

        BuildResult promptPreview = GradleRunner.create()
                .withProjectDir(selectionProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("previewBlog", "--select-blog", "--no-wait", "--port", "9194")
                .buildAndFail();
        assertTrue(promptPreview.getOutput().contains("1. Alpha Guide"));
        assertTrue(promptPreview.getOutput().contains("2. Beta Guide"));
        assertTrue(promptPreview.getOutput().contains("No selection received from the console."));

        Path singleProjectDir = testProjectDir.resolve("preview-single-app");
        Files.createDirectories(singleProjectDir.resolve("blogs/alpha"));
        Files.writeString(singleProjectDir.resolve("settings.gradle"),
                "rootProject.name = 'preview-single-app'");
        Files.writeString(singleProjectDir.resolve("build.gradle"), """
                plugins {
                    id 'java'
                    id 'io.github.krushnatkhawale.blogify'
                }

                version = '1.0.0'
                blogify {
                    siteTitle = 'Preview Selection Blog'
                }
                """);
        Files.writeString(singleProjectDir.resolve("blogs/alpha/index.md"), """
                ---
                title: "Alpha Guide"
                slug: "alpha-guide"
                ---
                Alpha guide content.
                """);

        BuildResult singlePreview = GradleRunner.create()
                .withProjectDir(singleProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("previewBlog", "--no-wait", "--port", "9195")
                .build();
        assertTrue(singlePreview.getOutput().contains("Selected Blog:      Alpha Guide"));
        assertTrue(singlePreview.getOutput().contains(
                "http://localhost:9195/preview-selection-blog/1.0.0/"),
                singlePreview.getOutput());
        assertFalse(singlePreview.getOutput().contains("Select a blog to preview:"));

        BuildResult promptPublish = GradleRunner.create()
                .withProjectDir(selectionProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("publishBlog")
                .buildAndFail();
        assertTrue(promptPublish.getOutput().contains("Select a blog to publish:"));
        assertTrue(promptPublish.getOutput().contains("1. Alpha Guide"));
        assertTrue(promptPublish.getOutput().contains("2. Beta Guide"));
        assertTrue(promptPublish.getOutput().contains("No selection received from the console."));

        BuildResult fullPublish = GradleRunner.create()
                .withProjectDir(selectionProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("publishBlog", "--all-blogs")
                .buildAndFail();
        assertFalse(fullPublish.getOutput().contains("Select a blog to publish:"));

        StringBuilder promptOutput = new StringBuilder();
        int selectedIndex = PreviewBlogTask.readSelection(
                java.util.List.of("Alpha Guide", "Beta Guide"),
                new ByteArrayInputStream("2\n".getBytes(StandardCharsets.UTF_8)),
                message -> promptOutput.append(message).append('\n'));
        assertEquals(1, selectedIndex);
        assertTrue(promptOutput.toString().contains("Enter a number [1]"));
    }

    @Test
    void testHtmlFormatGeneration() throws IOException {
        Path htmlProjectDir = testProjectDir.resolve("html-app");
        Files.createDirectories(htmlProjectDir);

        Files.writeString(htmlProjectDir.resolve("settings.gradle"), "rootProject.name = 'html-app'");

        String buildScript = """
                plugins {
                    id 'java'
                    id 'io.github.krushnatkhawale.blogify'
                }

                blogify {
                    siteTitle = 'HTML Engineering Blog'
                    format = 'html'
                }
                """;
        Files.writeString(htmlProjectDir.resolve("build.gradle"), buildScript);

        Path srcDir = htmlProjectDir.resolve("src/main/java/com/example");
        Files.createDirectories(srcDir);

        String sampleSource = """
                package com.example;

                import io.github.krushnatkhawale.blogify.core.annotation.BlogPost;

                @BlogPost(
                    title = "Static HTML Article",
                    slug = "static-html-article",
                    author = "Web Team"
                )
                public class ArticleService {}
                """;
        Files.writeString(srcDir.resolve("ArticleService.java"), sampleSource);

        BuildResult result = GradleRunner.create()
                .withProjectDir(htmlProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("generateBlog", "--stacktrace")
                .build();

        Path outputDir = htmlProjectDir.resolve("build/blog");
        Path noJekyll = outputDir.resolve(".nojekyll");
        Path cssFile = outputDir.resolve("style.css");
        Path indexFile = outputDir.resolve("index.html");
        Path postFile = outputDir.resolve("static-html-article.html");

        assertTrue(Files.exists(noJekyll), ".nojekyll should exist");
        assertTrue(Files.exists(cssFile), "style.css should exist");
        assertTrue(Files.exists(indexFile), "index.html should exist");
        assertTrue(Files.exists(postFile), "static-html-article.html should exist");
    }

    @Test
    void testGenerateBlogWithConfiguredBlogHome(@TempDir Path blogHomeProjectDir) throws IOException {
        Files.writeString(blogHomeProjectDir.resolve("settings.gradle"), "rootProject.name = 'bloghome-app'");

        String buildScript = """
                plugins {
                    id 'java'
                    id 'io.github.krushnatkhawale.blogify'
                }

                blogify {
                    siteTitle = 'Configured Blog'
                    blogHome = 'https://krushnatkhawale.github.io/#/blogs'
                }
                """;
        Files.writeString(blogHomeProjectDir.resolve("build.gradle"), buildScript);

        Path blogsDir = blogHomeProjectDir.resolve("blogs/my-post");
        Files.createDirectories(blogsDir);
        String md = """
                ---
                title: "My Configured Post"
                slug: "my-post"
                home: true
                ---
                # Content
                """;
        Files.writeString(blogsDir.resolve("index.md"), md);

        BuildResult result = GradleRunner.create()
                .withProjectDir(blogHomeProjectDir.toFile())
                .withPluginClasspath()
                .withArguments("generateBlog", "--stacktrace")
                .build();

        Path previewIndex = blogHomeProjectDir.resolve("build/blog/preview/index.html");
        assertTrue(Files.exists(previewIndex), "preview/index.html should exist");

        String previewHtml = Files.readString(previewIndex);
        assertTrue(previewHtml.contains("href=\"https://krushnatkhawale.github.io/#/blogs\""),
                "preview HTML should contain configured blogHome URL");
        assertTrue(previewHtml.contains("← Back to Blogs"), "should have back to blogs link");
    }

    @Test
    void testMultiModuleBlogGeneration() throws IOException {
        Path multiProjectDir = testProjectDir.resolve("multi-app");
        Files.createDirectories(multiProjectDir);

        Files.writeString(multiProjectDir.resolve("settings.gradle"),
                "rootProject.name = 'multi-app'\ninclude 'adapter', 'springai-batch-metadata-client'");

        Files.createDirectories(multiProjectDir.resolve("adapter"));
        Files.createDirectories(multiProjectDir.resolve("springai-batch-metadata-client"));

        String buildScript = """
                plugins {
                    id 'io.github.krushnatkhawale.blogify' apply false
                }

                subprojects {
                    apply plugin: 'java'
                    apply plugin: 'io.github.krushnatkhawale.blogify'
                    version = '1.0.0'
                }
                """;
        Files.writeString(multiProjectDir.resolve("build.gradle"), buildScript);

        // Root blogs/adapter and blogs/springai-batch-metadata-client
        Path adapterBlogDir = multiProjectDir.resolve("blogs/adapter");
        Files.createDirectories(adapterBlogDir);
        String adapterMd = """
                ---
                title: "Adapter Architecture Guide"
                siteTitle: "Spring Batch Integration Adapter"
                ---
                Adapter guide content.
                """;
        Files.writeString(adapterBlogDir.resolve("index.md"), adapterMd);

        Path clientBlogDir = multiProjectDir.resolve("blogs/springai-batch-metadata-client");
        Files.createDirectories(clientBlogDir);
        String clientMd = """
                ---
                title: "Client Architecture Guide"
                siteTitle: "SpringAI Batch Metadata Client"
                ---
                Client guide content.
                """;
        Files.writeString(clientBlogDir.resolve("index.md"), clientMd);

        // Run both submodules' generateBlog tasks
        BuildResult result = GradleRunner.create()
                .withProjectDir(multiProjectDir.toFile())
                .withPluginClasspath()
                .withArguments(":adapter:generateBlog", ":springai-batch-metadata-client:generateBlog", "--stacktrace")
                .build();

        Path adapterOut = multiProjectDir.resolve("adapter/build/blog/adapter/spring-batch-integration-adapter/1.0.0/index.html");
        Path clientOut = multiProjectDir.resolve("springai-batch-metadata-client/build/blog/springai-batch-metadata-client/1.0.0/index.html");

        assertTrue(Files.exists(adapterOut), "Adapter versioned output should exist: " + adapterOut);
        assertTrue(Files.exists(clientOut), "Client versioned output should exist: " + clientOut);
        assertTrue(Files.readString(multiProjectDir.resolve("adapter/build/blog/blogs.json"))
                        .contains("/adapter/spring-batch-integration-adapter/1.0.0/"),
                "Adapter portfolio URL should include the submodule path");
        assertTrue(Files.readString(multiProjectDir.resolve("springai-batch-metadata-client/build/blog/blogs.json"))
                        .contains("/springai-batch-metadata-client/1.0.0/"),
                "Client portfolio URL should include the submodule path");

        BuildResult previewResult = GradleRunner.create()
                .withProjectDir(multiProjectDir.toFile())
                .withPluginClasspath()
                .withArguments(":adapter:previewBlog", "--no-wait", "--port", "9192")
                .build();
        assertTrue(previewResult.getOutput().contains(
                        "http://localhost:9192/adapter/spring-batch-integration-adapter/1.0.0/"),
                "Preview URL should include the submodule path");

        String adapterHtml = Files.readString(adapterOut);
        assertTrue(adapterHtml.contains("Adapter Architecture Guide"));

        String clientHtml = Files.readString(clientOut);
        assertTrue(clientHtml.contains("Client Architecture Guide"));
    }

    @Test
    void testMultiModuleRouteDoesNotRepeatModuleSlug() throws IOException {
        Path multiProjectDir = testProjectDir.resolve("duplicate-route-app");
        Files.createDirectories(multiProjectDir);
        Files.writeString(multiProjectDir.resolve("settings.gradle"),
                "rootProject.name = 'duplicate-route-app'\ninclude 'adapter'");
        Files.createDirectories(multiProjectDir.resolve("adapter"));

        String buildScript = """
                plugins {
                    id 'io.github.krushnatkhawale.blogify' apply false
                }

                subprojects {
                    apply plugin: 'java'
                    apply plugin: 'io.github.krushnatkhawale.blogify'
                    version = '0.1.0'
                }
                """;
        Files.writeString(multiProjectDir.resolve("build.gradle"), buildScript);

        Path blogDir = multiProjectDir.resolve("blogs/adapter");
        Files.createDirectories(blogDir);
        Files.writeString(blogDir.resolve("index.md"), """
                ---
                title: "Adapter Guide"
                ---
                Adapter guide content.
                """);

        BuildResult result = GradleRunner.create()
                .withProjectDir(multiProjectDir.toFile())
                .withPluginClasspath()
                .withArguments(":adapter:generateBlog", "--stacktrace")
                .build();

        Path adapterOut = multiProjectDir.resolve("adapter/build/blog/adapter/0.1.0/index.html");
        Path duplicateOut = multiProjectDir.resolve("adapter/build/blog/adapter/adapter/0.1.0/index.html");
        assertTrue(Files.exists(adapterOut), "Adapter site should use one adapter path segment");
        assertFalse(Files.exists(duplicateOut), "Adapter site should not repeat the adapter path segment");
        assertTrue(Files.readString(multiProjectDir.resolve("adapter/build/blog/blogs.json"))
                        .contains("/adapter/0.1.0/"),
                "Portfolio URL should not repeat the adapter path segment");
        assertTrue(result.getOutput().contains("http://localhost:8080/adapter/0.1.0/"),
                "Logged preview URL should not repeat the adapter path segment");
    }
}

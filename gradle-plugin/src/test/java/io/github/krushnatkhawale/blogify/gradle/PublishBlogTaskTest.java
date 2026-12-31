package io.github.krushnatkhawale.blogify.gradle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublishBlogTaskTest {

    @TempDir
    Path siteDir;

    @Test
    void oneBlogIsSelectedWithoutPrompting() throws IOException {
        BlogSelection.Entry blog = new BlogSelection.Entry(
                "alpha-guide", "Alpha Guide", "https://example.com/alpha-guide/");
        List<String> messages = new ArrayList<>();

        BlogSelection.Entry selected = BlogSelection.select(
                List.of(blog),
                true,
                new ByteArrayInputStream(new byte[0]),
                messages::add,
                "publish");

        assertEquals(blog, selected);
        assertTrue(messages.isEmpty());
    }

    @Test
    void versionedSubpathDoesNotTreatArticleDirectoryAsVersion() throws IOException {
        Path versionRoot = siteDir.resolve("service-blog/1.2.0");
        Files.createDirectories(versionRoot.resolve("alpha-guide"));
        Files.writeString(versionRoot.resolve("index.html"), "<html>Blog index</html>");
        Files.writeString(versionRoot.resolve("alpha-guide/index.html"), "<html>Article</html>");
        Files.writeString(siteDir.resolve("blogs.json"), """
                [{"id":"alpha-guide","title":"Alpha Guide",
                  "link":"https://example.com/service-blog/1.2.0/alpha-guide/"}]
                """);

        assertEquals("service-blog/1.2.0/",
                BlogSelection.detectVersionedSubpath(siteDir.toFile()));
    }

    @Test
    void selectedPublishIncludesOnlySelectedArticleAndRequiredAssets() throws IOException {
        String subpath = "service-blog/1.2.0/";
        Path versionDir = siteDir.resolve(subpath);
        Path selectedPage = versionDir.resolve("alpha-guide/index.html");
        Files.createDirectories(selectedPage.getParent());
        Files.writeString(selectedPage, """
                <!doctype html>
                <html><head><base href="../"></head>
                <body><img src="diagram.svg"></body></html>
                """);

        Path otherPage = versionDir.resolve("beta-guide/index.html");
        Files.createDirectories(otherPage.getParent());
        Files.writeString(otherPage, "<html>Other guide</html>");
        Files.writeString(versionDir.resolve("diagram.svg"), "<svg></svg>");
        Files.writeString(versionDir.resolve("unused.svg"), "<svg></svg>");
        Files.writeString(versionDir.resolve("style.css"), "body {}");
        Files.writeString(siteDir.resolve(".nojekyll"), "");
        Files.writeString(siteDir.resolve("blogs.json"), "[]");
        Files.writeString(versionDir.resolve("blogs.json"), "[]");

        Set<Path> files = PublishBlogTask.selectedPublicationFiles(
                siteDir.toFile(),
                subpath,
                new BlogSelection.Entry("alpha-guide", "Alpha Guide",
                        "https://example.com/service-blog/1.2.0/alpha-guide/"));

        assertTrue(files.contains(Path.of(".nojekyll")));
        assertTrue(files.contains(Path.of("blogs.json")));
        assertTrue(files.contains(Path.of(subpath, "blogs.json")));
        assertTrue(files.contains(Path.of(subpath, "style.css")));
        assertTrue(files.contains(Path.of(subpath, "alpha-guide/index.html")));
        assertTrue(files.contains(Path.of(subpath, "diagram.svg")));
        assertFalse(files.contains(Path.of(subpath, "beta-guide/index.html")));
        assertFalse(files.contains(Path.of(subpath, "unused.svg")));
    }

    @Test
    void selectedHomePageIsIncludedWhenItsUrlIsTheVersionRoot() throws IOException {
        String subpath = "service-blog/1.2.0/";
        Path homePage = siteDir.resolve(subpath).resolve("index.html");
        Files.createDirectories(homePage.getParent());
        Files.writeString(homePage, "<html>Home post</html>");

        Set<Path> files = PublishBlogTask.selectedPublicationFiles(
                siteDir.toFile(),
                subpath,
                new BlogSelection.Entry("home-guide", "Home Guide",
                        "https://example.com/service-blog/1.2.0/"));

        assertTrue(files.contains(Path.of(subpath, "index.html")));
    }
}

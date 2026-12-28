package io.github.krushnatkhawale.blogify.gradle;

import io.github.krushnatkhawale.blogify.core.generator.BlogifyEngine;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.IgnoreEmptyDirectories;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@CacheableTask
public abstract class GenerateBlogTask extends DefaultTask {

    @InputFiles
    @Optional
    @IgnoreEmptyDirectories
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getSourceDir();

    @InputFiles
    @Optional
    @IgnoreEmptyDirectories
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getBlogsDir();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDir();

    @Input
    public abstract Property<String> getSiteTitle();

    @org.gradle.api.tasks.options.Option(option = "site-title", description = "Site title for the blog.")
    public void setSiteTitleOption(String siteTitle) {
        getSiteTitle().set(siteTitle);
    }

    @Input
    public abstract Property<String> getFormat();

    @Input
    @Optional
    public abstract Property<String> getTheme();

    @Input
    @Optional
    public abstract Property<String> getRepoUrl();

    @Input
    public abstract Property<Boolean> getGenerateIndex();

    @Input
    @Optional
    public abstract Property<Boolean> getIncludeDrafts();

    @org.gradle.api.tasks.options.Option(option = "include-drafts", description = "Include draft articles in the generated output.")
    public void setIncludeDraftsOption(boolean include) {
        getIncludeDrafts().set(include);
    }

    @Input
    @Optional
    public abstract Property<String> getBlogHome();

    @org.gradle.api.tasks.options.Option(option = "blog-home", description = "URL of external blog home (e.g. portfolio blogs page).")
    public void setBlogHomeOption(String blogHome) {
        getBlogHome().set(blogHome);
    }

    @Input
    @Optional
    public abstract Property<String> getSiteUrl();

    @org.gradle.api.tasks.options.Option(option = "site-url", description = "Public base URL of this blog.")
    public void setSiteUrlOption(String siteUrl) {
        getSiteUrl().set(siteUrl);
    }

    @Input
    @Optional
    public abstract Property<String> getGoogleAnalyticsId();

    @org.gradle.api.tasks.options.Option(option = "google-analytics-id", description = "Google Analytics Measurement ID (e.g. G-5BJKLL1EXD).")
    public void setGoogleAnalyticsIdOption(String gaId) {
        getGoogleAnalyticsId().set(gaId);
    }

    @Input
    @Optional
    public abstract Property<Boolean> getEnableVisitorCounter();

    @org.gradle.api.tasks.options.Option(option = "enable-visitor-counter", description = "Enable on-page live visitor count badge.")
    public void setEnableVisitorCounterOption(boolean enable) {
        getEnableVisitorCounter().set(enable);
    }

    @Input
    @Optional
    public abstract Property<String> getCounterNamespace();

    @org.gradle.api.tasks.options.Option(option = "counter-namespace", description = "Custom namespace for visitor counter.")
    public void setCounterNamespaceOption(String namespace) {
        getCounterNamespace().set(namespace);
    }

    @TaskAction
    public void generate() throws IOException {
        File src = getSourceDir().getAsFile().getOrNull();
        File blogs = getBlogsDir().getAsFile().getOrNull();
        File out = getOutputDir().getAsFile().get();

        List<File> scanDirs = new ArrayList<>();
        if (blogs != null && blogs.exists()) {
            scanDirs.add(blogs);
            getLogger().info("[Blogify] Included root blogs directory: {}", blogs.getAbsolutePath());
        }
        if (src != null && src.exists()) {
            scanDirs.add(src);
            getLogger().info("[Blogify] Included source directory: {}", src.getAbsolutePath());
        }

        if (scanDirs.isEmpty()) {
            getLogger().warn("[Blogify] Neither sourceDir ({}) nor blogsDir ({}) exists. Skipping generation.", src, blogs);
            return;
        }

        String format = getFormat().getOrElse("github-pages");
        String theme = getTheme().getOrElse("primer");

        getLogger().lifecycle("[Blogify] Scanning {} directory/directories for blog content (format: {}, theme: {})...",
                scanDirs.size(), format, theme);

        if (out.exists()) {
            deleteRecursively(out.toPath());
        }

        boolean includeDrafts = getIncludeDrafts().getOrElse(false);
        String blogHome = getBlogHome().getOrNull();
        if (blogHome != null && blogHome.isBlank()) {
            blogHome = null;
        }

        String siteUrl = getSiteUrl().getOrNull();
        if (siteUrl != null && siteUrl.isBlank()) {
            siteUrl = null;
        }

        String gaId = getGoogleAnalyticsId().getOrNull();
        if (gaId != null && gaId.isBlank()) {
            gaId = null;
        }

        boolean enableCounter = getEnableVisitorCounter().getOrElse(false);
        String counterNamespace = getCounterNamespace().getOrNull();
        if (counterNamespace != null && counterNamespace.isBlank()) {
            counterNamespace = null;
        }

        if (getProject().hasProperty("siteTitle")) {
            String pTitle = String.valueOf(getProject().property("siteTitle"));
            if (pTitle != null && !pTitle.isBlank()) {
                getSiteTitle().set(pTitle);
            }
        }

        String version = getProject().getVersion() != null ? getProject().getVersion().toString() : "";
        String pathPrefix = getProject() == getProject().getRootProject() ? "" : getProject().getName();

        BlogifyEngine engine = new BlogifyEngine();
        List<Path> generated = engine.generate(
                scanDirs,
                out,
                getSiteTitle().get(),
                getGenerateIndex().get(),
                format,
                theme,
                includeDrafts,
                blogHome,
                siteUrl,
                gaId,
                enableCounter,
                counterNamespace,
                version,
                pathPrefix
        );

        getLogger().lifecycle("[Blogify] Generated {} blog artifact(s) into {}", generated.size(), out.getAbsolutePath());
        for (Path p : generated) {
            getLogger().info("[Blogify] - {}", p.getFileName());
        }

        String portfolioJson = engine.getLastGeneratedPortfolioJson();
        if (portfolioJson != null && !portfolioJson.isBlank()) {
            getLogger().lifecycle("");
            getLogger().lifecycle("======================================================================");
            getLogger().lifecycle("  📋 Portfolio / Blog Hub JSON (for your frontend/src/data/blogs.json):");
            getLogger().lifecycle("======================================================================");
            getLogger().lifecycle(portfolioJson.trim());
            getLogger().lifecycle("======================================================================");
            String slug = engine.getLastResolvedSlug();
            String ver = engine.getLastResolvedVersion();
            String routeSlug = pathPrefix.isBlank() ? slug : pathPrefix + "/" + slug;
            String subpath = !slug.isBlank() ? (!ver.isBlank() ? routeSlug + "/" + ver + "/" : routeSlug + "/") : "";
            if (!subpath.isBlank()) {
                getLogger().lifecycle("  💻 Localhost URL:      http://localhost:8080/{}", subpath);
                if (siteUrl != null && !siteUrl.isBlank()) {
                    String base = siteUrl.endsWith("/") ? siteUrl.substring(0, siteUrl.length() - 1) : siteUrl;
                    getLogger().lifecycle("  🌐 Deployed Blog URL:  {}/{}", base, subpath);
                }
                getLogger().lifecycle("  Tip: Run './gradlew previewBlog' to test this blog locally.");
                getLogger().lifecycle("======================================================================");
            }
            getLogger().lifecycle("");
        }
    }

    private void deleteRecursively(Path path) {
        try {
            if (Files.exists(path)) {
                Files.walk(path)
                        .sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            }
        } catch (Exception ignored) {
        }
    }
}

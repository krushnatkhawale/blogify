package io.github.krushnatkhawale.blogify.gradle;

import groovy.json.JsonOutput;
import groovy.json.JsonSlurper;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.work.DisableCachingByDefault;

/**
 * Publishes the generated static blog directly to GitHub Pages (gh-pages branch)
 * from the local development environment on-demand without requiring GitHub Actions.
 */
@DisableCachingByDefault(because = "Publishes to remote git repository")
public abstract class PublishBlogTask extends DefaultTask {

    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getOutputDir();

    @Input
    public abstract Property<String> getPublishBranch();

    @Input
    public abstract Property<String> getPublishRemote();

    @Input
    @Optional
    public abstract Property<String> getPublishMessage();

    @Input
    @Optional
    public abstract Property<Boolean> getDryRun();

    @Input
    @Optional
    public abstract Property<String> getRepoUrl();

    @Input
    @Optional
    public abstract Property<String> getSiteUrl();

    @Input
    @Optional
    public abstract Property<Integer> getPreviewPort();

    @Input
    @Optional
    public abstract Property<Boolean> getAllBlogs();

    @Option(option = "branch", description = "Target git branch for GitHub Pages publication (default: gh-pages)")
    public void setBranchOption(String branch) {
        getPublishBranch().set(branch);
    }

    @Option(option = "remote", description = "Git remote name or URL (default: origin)")
    public void setRemoteOption(String remote) {
        getPublishRemote().set(remote);
    }

    @Option(option = "message", description = "Custom commit message for published blog")
    public void setMessageOption(String message) {
        getPublishMessage().set(message);
    }

    @Option(option = "simulate", description = "Simulate publication without actually pushing to remote")
    public void setSimulateOption(boolean simulate) {
        getDryRun().set(simulate);
    }

    @Option(option = "select-blog", description = "Select one generated blog to publish (the default when multiple blogs exist).")
    public void setSelectBlogOption(boolean selectBlog) {
        getAllBlogs().set(!selectBlog);
    }

    @Option(option = "all-blogs", description = "Publish the complete generated site instead of selecting one blog.")
    public void setAllBlogsOption(boolean allBlogs) {
        getAllBlogs().set(allBlogs);
    }

    @TaskAction
    public void publish() throws IOException {
        File outDir = getOutputDir().getAsFile().get();
        File siteDir = outDir;

        // Determine the actual static site directory (preview directory contains compiled HTML/CSS/.nojekyll)
        File previewSubDir = new File(outDir, "preview");
        if (new File(previewSubDir, "index.html").exists()) {
            siteDir = previewSubDir;
        } else if (!new File(outDir, "index.html").exists()) {
            throw new GradleException("[Blogify] No index.html found in " + outDir.getAbsolutePath() +
                    ". Ensure 'generateBlog' runs first.");
        }

        // Ensure .nojekyll is present to bypass Jekyll processing on GitHub Pages
        File noJekyll = new File(siteDir, ".nojekyll");
        if (!noJekyll.exists()) {
            Files.writeString(noJekyll.toPath(), "# GitHub Pages: bypass Jekyll\n", StandardCharsets.UTF_8);
        }

        String subpath = BlogSelection.detectVersionedSubpath(siteDir);
        BlogSelection.Entry selectedBlog = null;
        if (!getAllBlogs().getOrElse(false)) {
            List<BlogSelection.Entry> blogs = BlogSelection.readEntries(new File(siteDir, "blogs.json"));
            if (blogs.isEmpty()) {
                throw new GradleException("[Blogify] No generated blog entries found in "
                        + new File(siteDir, "blogs.json").getAbsolutePath());
            }
            selectedBlog = BlogSelection.select(
                    blogs,
                    true,
                    System.in,
                    message -> getLogger().lifecycle(message),
                    "publish");
            validateBlogId(selectedBlog);
        }

        File rootProjectDir = getProject().getRootProject().getProjectDir();
        String remote = getPublishRemote().getOrElse("origin");
        String branch = getPublishBranch().getOrElse("gh-pages");
        boolean isDryRun = getDryRun().getOrElse(false);

        // 1. Verify git is available
        verifyGitAvailable(rootProjectDir);

        // 2. Resolve remote repository URL
        String remoteUrl = resolveRemoteUrl(rootProjectDir, remote);

        // 3. Obtain current source commit SHA for traceability
        String sourceSha = getSourceCommitSha(rootProjectDir);

        // 4. Determine commit message
        String message = getPublishMessage().getOrNull();
        if (message == null || message.isBlank()) {
            message = "Deploy blog" + (sourceSha.isBlank() ? "" : " [commit " + sourceSha + "]") + " [skip ci]";
        }

        // 5. Detect versioned subpath, localhost URL, and deployed URL
        int previewPort = getPreviewPort().getOrElse(8080);
        String localRoute = subpath;
        if (selectedBlog != null) {
            localRoute += selectedBlog.id() + "/";
        }
        String localUrl = localRoute.isBlank()
                ? "http://localhost:" + previewPort + "/"
                : "http://localhost:" + previewPort + "/" + localRoute;
        String deployedUrl = selectedBlog == null
                ? resolveDeployedBlogUrl(siteDir, remoteUrl, subpath)
                : selectedBlog.link();

        getLogger().lifecycle("");
        getLogger().lifecycle("======================================================================");
        getLogger().lifecycle("  ⚡ Blogify On-Demand Publisher");
        getLogger().lifecycle("  Source Site:           {}", siteDir.getAbsolutePath());
        getLogger().lifecycle("  Remote:                {} ({})", remote, remoteUrl);
        getLogger().lifecycle("  Target Branch:         {}", branch);
        getLogger().lifecycle("  Commit Note:           {}", message);
        getLogger().lifecycle("  Dry Run:               {}", isDryRun ? "YES (simulation only)" : "NO (will push)");
        if (selectedBlog != null) {
            getLogger().lifecycle("  Selected Blog:         {}", selectedBlog.title());
            getLogger().lifecycle("  Publish Scope:         selected article only");
        }
        getLogger().lifecycle("----------------------------------------------------------------------");
        if (!deployedUrl.isBlank()) {
            getLogger().lifecycle("  🌐 Deployed Blog URL:  {}", deployedUrl);
        }
        getLogger().lifecycle("  💻 Localhost URL:      {}", localUrl);
        if (!deployedUrl.isBlank()) {
            getLogger().lifecycle("  📋 Link for blogs.json: {}", deployedUrl);
        }
        getLogger().lifecycle("======================================================================");
        getLogger().lifecycle("");

        // 6. Initialize isolated temporary git publication workspace
        File tempWorkDir = new File(getTemporaryDir(), "gh-pages-publish-" + System.currentTimeMillis());
        if (tempWorkDir.exists()) {
            deleteRecursively(tempWorkDir.toPath());
        }
        tempWorkDir.mkdirs();

        try {
            executeGitCommand(tempWorkDir, "init");
            executeGitCommand(tempWorkDir, "remote", "add", "origin", remoteUrl);

            boolean branchExists = false;
            try {
                CommandResult lsRemote = executeGitCommand(tempWorkDir, "ls-remote", "--heads", "origin", branch);
                if (!lsRemote.output.isBlank()) {
                    branchExists = true;
                }
            } catch (Exception ignored) {
            }

            if (branchExists) {
                getLogger().lifecycle("[Blogify] Fetching existing '{}' branch to merge publication safely...", branch);
                executeGitCommand(tempWorkDir, "fetch", "--depth=1", "origin", branch);
                executeGitCommand(tempWorkDir, "checkout", "-b", branch, "origin/" + branch);
            } else {
                getLogger().lifecycle("[Blogify] Initializing new orphan '{}' branch on remote...", branch);
                executeGitCommand(tempWorkDir, "checkout", "--orphan", branch);
            }

            // Non-destructively overlay files from siteDir into tempWorkDir
            overlayPublishDirectory(siteDir, tempWorkDir, selectedBlog, subpath);
            if (selectedBlog != null) {
                ensureSelectedLandingPage(tempWorkDir, subpath, selectedBlog);
            }

            // Ensure .nojekyll is present at target root
            File targetNoJekyll = new File(tempWorkDir, ".nojekyll");
            if (!targetNoJekyll.exists()) {
                Files.writeString(targetNoJekyll.toPath(), "# GitHub Pages: bypass Jekyll\n", StandardCharsets.UTF_8);
            }

            // Configure local committer name/email for this publication commit
            executeGitCommand(tempWorkDir, "config", "user.name", "Blogify Publisher");
            executeGitCommand(tempWorkDir, "config", "user.email", "blogify@users.noreply.github.com");

            executeGitCommand(tempWorkDir, "add", "-A");

            // Check if there is anything to commit
            CommandResult statusRes = executeGitCommand(tempWorkDir, "status", "--porcelain");
            if (statusRes.output.isBlank()) {
                getLogger().lifecycle("[Blogify] No changes detected in blog output. Publishing is already up to date.");
                getLogger().lifecycle("");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("  ⚡ Blog Already Up to Date");
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  🌐 Deployed Blog URL:   {}", deployedUrl);
                }
                getLogger().lifecycle("  💻 Localhost URL:       {}", localUrl);
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  📋 Link for blogs.json: {}", deployedUrl);
                }
                getLogger().lifecycle("  Tip: Run './gradlew previewBlog' to view locally at the localhost URL above.");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("");
                return;
            }

            executeGitCommand(tempWorkDir, "commit", "-m", message);

            if (isDryRun) {
                getLogger().lifecycle("[Blogify] [DRY RUN] Successfully prepared publication commit. Skipping 'git push'.");
                getLogger().lifecycle("");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("  ⚡ Publication Simulated Successfully (Dry Run)");
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  🌐 Deployed Blog URL:   {}", deployedUrl);
                }
                getLogger().lifecycle("  💻 Localhost URL:       {}", localUrl);
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  📋 Link for blogs.json: {}", deployedUrl);
                }
                getLogger().lifecycle("  Tip: Run './gradlew previewBlog' to test locally before pushing.");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("");
            } else {
                getLogger().lifecycle("[Blogify] Pushing static blog to {} ({branch})...", remoteUrl, branch);
                if (branchExists) {
                    executeGitCommand(tempWorkDir, "push", "origin", branch);
                } else {
                    executeGitCommand(tempWorkDir, "push", "-u", "origin", branch);
                }
                getLogger().lifecycle("");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("  🚀 Blog published successfully to branch '{}'!", branch);
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  🌐 Deployed Blog URL:   {}", deployedUrl);
                }
                getLogger().lifecycle("  💻 Localhost URL:       {}", localUrl);
                if (!deployedUrl.isBlank()) {
                    getLogger().lifecycle("  📋 Link for blogs.json: {}", deployedUrl);
                }
                getLogger().lifecycle("  GitHub Pages will serve this branch automatically.");
                getLogger().lifecycle("  Tip: Run './gradlew previewBlog' to view locally at the localhost URL above.");
                getLogger().lifecycle("======================================================================");
                getLogger().lifecycle("");
            }
        } finally {
            if (tempWorkDir.exists()) {
                deleteRecursively(tempWorkDir.toPath());
            }
        }
    }

    private void overlayPublishDirectory(File srcDir, File destDir,
                                         BlogSelection.Entry selectedBlog, String subpath) throws IOException {
        Set<Path> selectedFiles = selectedBlog == null
                ? Set.of()
                : selectedPublicationFiles(srcDir, subpath, selectedBlog);

        try (var stream = Files.walk(srcDir.toPath())) {
            for (Path source : stream.filter(Files::isRegularFile).toList()) {
                Path relativePath = srcDir.toPath().relativize(source);
                if (selectedBlog != null && !selectedFiles.contains(relativePath)) {
                    continue;
                }

                Path destination = destDir.toPath().resolve(relativePath);
                if (relativePath.getFileName().toString().equals("blogs.json")) {
                    mergeBlogsJson(source.toFile(), destination.toFile(),
                            selectedBlog == null ? null : selectedBlog.id());
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    static Set<Path> selectedPublicationFiles(File siteDir, String subpath,
                                              BlogSelection.Entry selectedBlog) throws IOException {
        Path versionRoot = subpath.isBlank() ? Path.of("") : Path.of(subpath).normalize();
        Path selectedDirectory = versionRoot.resolve(selectedBlog.id()).normalize();
        if (selectedDirectory.isAbsolute() || selectedDirectory.startsWith("..")
                || selectedBlog.id().isBlank()) {
            throw new GradleException("[Blogify] Selected blog has an invalid id: " + selectedBlog.id());
        }

        Path selectedPage = selectedDirectory.resolve("index.html");
        Path legacyPage = versionRoot.resolve(selectedBlog.id() + ".html");
        Path versionRootPage = versionRoot.resolve("index.html");
        boolean versionRootLink = isVersionRootLink(selectedBlog, subpathFrom(versionRoot));
        Path pageToPublish;
        if (Files.isRegularFile(siteDir.toPath().resolve(selectedPage))) {
            pageToPublish = selectedPage;
        } else if (versionRootLink && Files.isRegularFile(siteDir.toPath().resolve(versionRootPage))) {
            pageToPublish = versionRootPage;
        } else if (Files.isRegularFile(siteDir.toPath().resolve(legacyPage))) {
            pageToPublish = legacyPage;
        } else {
            throw new GradleException("[Blogify] Generated page not found for selected blog '"
                    + selectedBlog.title() + "' under " + siteDir.toPath().resolve(versionRoot));
        }

        Set<Path> files = new LinkedHashSet<>();
        addIfRegularFile(files, siteDir.toPath(), Path.of(".nojekyll"));
        addIfRegularFile(files, siteDir.toPath(), Path.of("blogs.json"));
        addIfRegularFile(files, siteDir.toPath(), versionRoot.resolve("blogs.json"));
        addIfRegularFile(files, siteDir.toPath(), versionRoot.resolve("style.css"));
        if (versionRootLink) {
            addIfRegularFile(files, siteDir.toPath(), versionRootPage);
        }

        if (pageToPublish.equals(selectedPage)) {
            try (var stream = Files.walk(siteDir.toPath().resolve(selectedDirectory))) {
                stream.filter(Files::isRegularFile)
                        .map(siteDir.toPath()::relativize)
                        .forEach(files::add);
            }
        } else {
            addIfRegularFile(files, siteDir.toPath(), pageToPublish);
        }

        addReferencedImages(files, siteDir.toPath(), versionRoot, pageToPublish);
        return files;
    }

    private static void addReferencedImages(Set<Path> files, Path siteRoot, Path versionRoot,
                                            Path articlePath) throws IOException {
        String html = Files.readString(siteRoot.resolve(articlePath), StandardCharsets.UTF_8);
        Matcher imageMatcher = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
                .matcher(html);
        while (imageMatcher.find()) {
            String source = imageMatcher.group(1);
            if (source.startsWith("/") || source.startsWith("//")
                    || source.startsWith("data:") || source.contains("://")) {
                continue;
            }
            Path imagePath;
            try {
                imagePath = versionRoot.resolve(source).normalize();
            } catch (RuntimeException e) {
                continue;
            }
            if (imagePath.startsWith(versionRoot) && Files.isRegularFile(siteRoot.resolve(imagePath))) {
                files.add(imagePath);
            }
        }
    }

    private static void addIfRegularFile(Set<Path> files, Path root, Path relativePath) {
        if (Files.isRegularFile(root.resolve(relativePath))) {
            files.add(relativePath);
        }
    }

    private void mergeBlogsJson(File source, File destination, String selectedId) throws IOException {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (destination.isFile()) {
            addBlogEntries(new JsonSlurper().parse(destination), merged, null);
        }

        Map<String, Object> incoming = new LinkedHashMap<>();
        addBlogEntries(new JsonSlurper().parse(source), incoming, selectedId);
        if (selectedId != null && !incoming.containsKey(selectedId)) {
            throw new GradleException("[Blogify] Selected blog '" + selectedId
                    + "' is missing from " + source.getAbsolutePath());
        }
        merged.putAll(incoming);

        Files.createDirectories(destination.toPath().getParent());
        Files.writeString(destination.toPath(),
                JsonOutput.prettyPrint(JsonOutput.toJson(new ArrayList<>(merged.values()))) + "\n",
                StandardCharsets.UTF_8);
    }

    private void addBlogEntries(Object parsed, Map<String, Object> destination, String selectedId) {
        if (!(parsed instanceof List<?> records)) {
            throw new GradleException("[Blogify] Expected a JSON array while merging blog catalog entries.");
        }
        for (Object record : records) {
            if (!(record instanceof Map<?, ?> entry) || !(entry.get("id") instanceof String id)) {
                throw new GradleException("[Blogify] Blog catalog entries must include a string id.");
            }
            if (selectedId == null || selectedId.equals(id)) {
                destination.put(id, record);
            }
        }
    }

    private void ensureSelectedLandingPage(File siteRoot, String subpath,
                                           BlogSelection.Entry selectedBlog) throws IOException {
        Path index = siteRoot.toPath().resolve("index.html");
        if (Files.exists(index)) {
            return;
        }

        String route = (subpath.isBlank() ? "" : subpath) + selectedBlog.id() + "/";
        String html = """
                <!doctype html>
                <html lang="en">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>%s</title></head>
                <body><main><h1>%s</h1><p><a href="%s">Read the published article</a></p></main></body>
                </html>
                """.formatted(escapeHtml(selectedBlog.title()), escapeHtml(selectedBlog.title()), escapeHtml(route));
        Files.writeString(index, html, StandardCharsets.UTF_8);
    }

    private void validateBlogId(BlogSelection.Entry blog) {
        Path id = Path.of(blog.id());
        if (blog.id().isBlank() || id.isAbsolute() || id.getNameCount() != 1
                || blog.id().contains("\\") || id.toString().equals(".") || id.toString().equals("..")) {
            throw new GradleException("[Blogify] Selected blog has an invalid id: " + blog.id());
        }
    }

    private static boolean isVersionRootLink(BlogSelection.Entry blog, String subpath) {
        String path = java.net.URI.create(blog.link()).getPath();
        if (path == null) {
            return false;
        }
        String normalizedPath = path.replaceAll("/+$", "");
        String normalizedSubpath = subpath.replaceAll("/+$", "");
        return normalizedSubpath.isBlank()
                ? normalizedPath.isBlank()
                : normalizedPath.endsWith("/" + normalizedSubpath);
    }

    private static String subpathFrom(Path versionRoot) {
        String path = versionRoot.toString().replace('\\', '/');
        return path.equals(".") ? "" : path;
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private void verifyGitAvailable(File workingDir) {
        try {
            executeGitCommand(workingDir, "--version");
        } catch (Exception e) {
            throw new GradleException("[Blogify] Git is required to publish to GitHub Pages. Please ensure git is installed and in your PATH.", e);
        }
    }

    private String resolveRemoteUrl(File workingDir, String remote) {
        if (remote.startsWith("http://") || remote.startsWith("https://") || remote.startsWith("git@")) {
            return remote;
        }

        try {
            CommandResult result = executeGitCommand(workingDir, "remote", "get-url", remote);
            String url = result.output.trim();
            if (!url.isBlank()) {
                return url;
            }
        } catch (Exception ignored) {
        }

        try {
            CommandResult result = executeGitCommand(workingDir, "config", "--get", "remote." + remote + ".url");
            String url = result.output.trim();
            if (!url.isBlank()) {
                return url;
            }
        } catch (Exception ignored) {
        }

        String fallbackRepo = getRepoUrl().getOrNull();
        if (fallbackRepo != null && !fallbackRepo.isBlank()) {
            return fallbackRepo.endsWith(".git") ? fallbackRepo : fallbackRepo + ".git";
        }

        throw new GradleException("[Blogify] Could not resolve URL for git remote '" + remote +
                "'. Ensure you are in a git repository with an existing remote, or configure repoUrl in build.gradle, or specify --remote=<url>.");
    }

    private String getSourceCommitSha(File workingDir) {
        try {
            CommandResult result = executeGitCommand(workingDir, "rev-parse", "--short", "HEAD");
            return result.output.trim();
        } catch (Exception e) {
            return "";
        }
    }

    private CommandResult executeGitCommand(File workingDir, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(Arrays.asList(args));

        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.directory(workingDir);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new GradleException("Git command failed (exit code " + exitCode + "): git " + String.join(" ", args) +
                        "\nOutput:\n" + output);
            }

            return new CommandResult(exitCode, output.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GradleException("Git execution interrupted", e);
        } catch (IOException e) {
            throw new GradleException("Failed to execute git command", e);
        }
    }

    private String resolveDeployedBlogUrl(File siteDir, String remoteUrl, String subpath) {
        File blogsJson = new File(siteDir, "blogs.json");
        if (blogsJson.exists()) {
            try {
                String content = Files.readString(blogsJson.toPath(), StandardCharsets.UTF_8);
                Pattern linkPattern = Pattern.compile("\"link\"\\s*:\\s*\"([^\"]+)\"");
                Matcher m = linkPattern.matcher(content);
                if (m.find()) {
                    return m.group(1);
                }
            } catch (Exception ignored) {
            }
        }

        String siteUrlVal = getSiteUrl().getOrNull();
        if (siteUrlVal != null && !siteUrlVal.isBlank()) {
            String base = siteUrlVal.endsWith("/") ? siteUrlVal.substring(0, siteUrlVal.length() - 1) : siteUrlVal;
            return subpath.isBlank() ? base + "/" : base + "/" + subpath;
        }

        if (remoteUrl != null && remoteUrl.contains("github.com")) {
            String repoPart = "";
            if (remoteUrl.contains("github.com/")) {
                repoPart = remoteUrl.substring(remoteUrl.indexOf("github.com/") + "github.com/".length());
            } else if (remoteUrl.contains("github.com:")) {
                repoPart = remoteUrl.substring(remoteUrl.indexOf("github.com:") + "github.com:".length());
            }
            if (repoPart.endsWith(".git")) {
                repoPart = repoPart.substring(0, repoPart.length() - 4);
            }
            String[] parts = repoPart.split("/");
            if (parts.length >= 2) {
                String owner = parts[0].toLowerCase();
                String repo = parts[1];
                if (repo.equalsIgnoreCase(owner + ".github.io")) {
                    return "https://" + owner + ".github.io/" + subpath;
                } else {
                    return "https://" + owner + ".github.io/" + repo + "/" + subpath;
                }
            }
        }
        return subpath.isBlank() ? "" : "https://<owner>.github.io/" + subpath;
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

    private record CommandResult(int exitCode, String output) {}
}

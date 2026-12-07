package io.github.ningmeng123.mite.client;

import com.google.gson.Gson;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import org.apache.maven.artifact.versioning.ComparableVersion;

/** Published files for the two MITE projects. @author NingMeng123 */
enum CurseForgeProject {
    MITE("mite", 1783573, "mite-modern", "(?:mite-modern|mite)"),
    ITE("modern_ite", 1783591, "mite-modern-ite", "(?:mite-modern-ite|modern-ite)");

    private static final Gson GSON = new Gson();
    private static final class Requests {
        private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }
    final String modId;
    private final int projectId;
    private final String slug;
    private final Pattern jarName;

    CurseForgeProject(String modId, int projectId, String slug, String artifactName) {
        this.modId = modId;
        this.projectId = projectId;
        this.slug = slug;
        this.jarName = Pattern.compile(artifactName
                + "-(\\d+(?:\\.\\d+)+(?:-(?:dev|alpha|beta|preview|rc|bugfix|hotfix)\\d*)?)\\.jar",
                Pattern.CASE_INSENSITIVE);
    }

    CompletableFuture<Optional<Release>> check(String installed) {
        // CurseForge's file filters for Minecraft 1.21.1 and NeoForge respectively.
        var endpoint = URI.create("https://www.curseforge.com/api/v1/mods/" + projectId
                + "/files?gameVersionId=11779&gameFlavorId=6&pageIndex=0&pageSize=50&sort=dateCreated&sortDescending=true");
        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json").header("User-Agent", "MITE-Modern Update Checker").GET().build();
        return Requests.HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenApply(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("CurseForge HTTP " + response.statusCode());
            return findUpdate(response.body(), installed);
        });
    }

    Optional<Release> findUpdate(String json, String installed) {
        var files = GSON.fromJson(json, FileList.class);
        var highest = comparable(installed);
        Release update = null;
        for (var file : files.data()) {
            if (file == null || file.projectId() != projectId || file.id() <= 0 || file.fileName() == null
                    || file.gameVersions() == null || !file.gameVersions().containsAll(List.of("1.21.1", "NeoForge"))) continue;
            var match = jarName.matcher(file.fileName());
            if (!match.matches()) continue;
            String version = match.group(1);
            var candidate = comparable(version);
            if (candidate.compareTo(highest) > 0) {
                highest = candidate;
                update = new Release(version, "https://www.curseforge.com/minecraft/mc-mods/" + slug + "/files/" + file.id());
            }
        }
        return Optional.ofNullable(update);
    }

    private static ComparableVersion comparable(String version) {
        // Maven knows alpha, release candidate and service pack ordering.
        return new ComparableVersion(version.toLowerCase(Locale.ROOT).replace("-dev", "-alpha")
                .replace("-preview", "-rc").replace("-bugfix", "-sp").replace("-hotfix", "-sp"));
    }

    record Release(String version, String url) {}
    private record FileList(List<ProjectFile> data) {}
    private record ProjectFile(int id, int projectId, String fileName, List<String> gameVersions) {}
}

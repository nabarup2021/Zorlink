package com.zorlink.youtube.clients.skeleton;

import com.sedmelluq.discord.lavaplayer.tools.*;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpClientTools;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.sedmelluq.discord.lavaplayer.track.AudioItem;
import com.sedmelluq.discord.lavaplayer.track.AudioReference;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.BasicAudioPlaylist;
import com.zorlink.youtube.CannotBeLoaded;
import com.zorlink.youtube.OptionDisabledException;
import com.zorlink.youtube.YoutubeAudioSourceManager;
import com.zorlink.youtube.cipher.CipherManager;
import com.zorlink.youtube.cipher.CipherManager.CachedPlayerScript;
import com.zorlink.youtube.clients.ClientConfig;
import com.zorlink.youtube.track.TemporalInfo;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity.COMMON;
import static com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity.SUSPICIOUS;

public abstract class NonMusicClient implements Client {
    private static final Logger log = LoggerFactory.getLogger(NonMusicClient.class);

    protected static String WEB_PLAYER_PARAMS = "2AMB";
    protected static String MOBILE_PLAYER_PARAMS = "CgIIAdgDAQ%3D%3D";

    protected int playlistPageCount = 6;

    @NotNull
    protected abstract ClientConfig getBaseClientConfig(@NotNull HttpInterface httpInterface);

    @NotNull
    protected JsonBrowser loadJsonResponse(@NotNull HttpInterface httpInterface,
                                           @NotNull HttpPost request,
                                           @NotNull String context) throws IOException {
        if (request.getEntity() instanceof StringEntity) {
            log.debug("Requesting {} ({}) with payload {}", request.getURI(), context, EntityUtils.toString(request.getEntity(), StandardCharsets.UTF_8));
        } else {
            log.debug("Requesting {} ({})", context, request.getURI());
        }

        try (CloseableHttpResponse response = httpInterface.execute(request)) {
            HttpClientTools.assertSuccessWithContent(response, context);

            HttpClientTools.assertJsonContentType(response);

            String json = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            log.trace("Response from {} ({}) {}", request.getURI(), context, json);

            return JsonBrowser.parse(json);
        }
    }

    @NotNull
    protected JsonBrowser loadTrackInfoFromInnertube(@NotNull YoutubeAudioSourceManager source,
                                                     @NotNull HttpInterface httpInterface,
                                                     @NotNull String videoId,
                                                     @Nullable PlayabilityStatus status) throws CannotBeLoaded, IOException {

        return loadTrackInfoFromInnertube(source, httpInterface, videoId, status, true);
    }

    @NotNull
    protected JsonBrowser loadTrackInfoFromInnertube(@NotNull YoutubeAudioSourceManager source,
                                                     @NotNull HttpInterface httpInterface,
                                                     @NotNull String videoId,
                                                     @Nullable PlayabilityStatus status,
                                                     boolean validatePlayabilityStatus) throws CannotBeLoaded, IOException {
        CipherManager cipherManager = source.getCipherManager();

        ClientConfig config = getBaseClientConfig(httpInterface);

        if (getOauthClient() == null && (status == null || status != PlayabilityStatus.NON_EMBEDDABLE)) {
            config.withClientField("clientScreen", "EMBED")
                .withThirdPartyEmbedUrl("https://google.com");
        }

        config.withRootField("videoId", videoId)
            .withRootField("racyCheckOk", true)
            .withRootField("contentCheckOk", true);

        String params = getPlayerParams();

        if (params != null) {
            config.withRootField("params", params);
        }

        if (isEmbedded()) {
            String encryptedHostFlags = fetchEncryptedHostFlags(videoId);
            if (encryptedHostFlags != null) {
                config.withEncryptedHostFlags(encryptedHostFlags);
            }
        }

        String payload = config.setAttributes(httpInterface).toJsonString();

        if (requirePlayerScript()) {
            CachedPlayerScript playerScript = cipherManager.getCachedPlayerScript(httpInterface);

            payload = config.withPlaybackSignatureTimestamp(playerScript.signatureTimestamp)
                    .setAttributes(httpInterface)
                    .toJsonString();
        }

        HttpPost request = new HttpPost(PLAYER_URL);
        request.setEntity(new StringEntity(payload, "UTF-8"));

        JsonBrowser json = loadJsonResponse(httpInterface, request, "player api response");
        JsonBrowser playabilityJson = json.get("playabilityStatus");
        JsonBrowser videoDetails = json.get("videoDetails");

        if (validatePlayabilityStatus || videoDetails.isNull()) {

            PlayabilityStatus playabilityStatus = getPlayabilityStatus(playabilityJson, status != null);

            if (playabilityStatus == PlayabilityStatus.NON_EMBEDDABLE) {
                if (isEmbedded()) {
                    throw new FriendlyException("Loading information for video failed", Severity.COMMON,
                        new RuntimeException("Non-embeddable video cannot be loaded by embedded client"));
                }

                json = loadTrackInfoFromInnertube(source, httpInterface, videoId, playabilityStatus, true);
                getPlayabilityStatus(json.get("playabilityStatus"), true);
            }
        }

        if (videoDetails.isNull()) {
            throw new FriendlyException("Loading information for video failed", Severity.SUSPICIOUS,
                new RuntimeException("Missing videoDetails block, JSON: " + json.format()));
        }

        if (!videoId.equals(videoDetails.get("videoId").text())) {
            throw new FriendlyException(
                "The video returned is not what was requested.",
                Severity.SUSPICIOUS,
                new RuntimeException("Incorrect video response, JSON: " + json.format())
            );
        }

        return json;
    }

    @Nullable
    protected String fetchEncryptedHostFlags(@NotNull String videoId) {
        String embedUrl = "https://www.youtube.com/embed/" + videoId;

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpGet request = new HttpGet(embedUrl);
            request.setHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");

            HttpResponse response = httpClient.execute(request);
            String html = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);

            Pattern pattern = Pattern.compile("\"encryptedHostFlags\":\"([^\"]+)\"");
            Matcher matcher = pattern.matcher(html);

            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IOException e) {
            log.debug("Failed to fetch encryptedHostFlags for video {}", videoId, e);
        }

        return null;
    }

    @NotNull
    protected JsonBrowser loadSearchResults(@NotNull HttpInterface httpInterface,
                                            @NotNull String searchQuery) {
        String payload = getBaseClientConfig(httpInterface)
            .withRootField("query", searchQuery)
            .withRootField("params", SEARCH_PARAMS)
            .setAttributes(httpInterface)
            .toJsonString();

        HttpPost request = new HttpPost(SEARCH_URL);
        request.setEntity(new StringEntity(payload, "UTF-8"));

        try {
            return loadJsonResponse(httpInterface, request, "search response");
        } catch (IOException e) {
            throw ExceptionTools.toRuntimeException(e);
        }
    }

    @NotNull
    protected List<AudioTrack> extractSearchResults(@NotNull YoutubeAudioSourceManager source,
                                                    @NotNull JsonBrowser json) {
        return json.get("contents")
            .get("sectionListRenderer")
            .get("contents")
            .values()
            .stream()
            .flatMap(item -> item.get("itemSectionRenderer").get("contents").values().stream())
            .map(item -> extractAudioTrack(item.get("compactVideoRenderer"), source))
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    @NotNull
    protected JsonBrowser loadMixResult(@NotNull HttpInterface httpInterface,
                                        @NotNull String mixId,
                                        @Nullable String selectedVideoId) {
        ClientConfig clientConfig = getBaseClientConfig(httpInterface)
            .withRootField("videoId", selectedVideoId)
            .withRootField("playlistId", mixId)
            .setAttributes(httpInterface);

        HttpPost request = new HttpPost(NEXT_URL);
        request.setEntity(new StringEntity(clientConfig.toJsonString(), "UTF-8"));

        try {
            return loadJsonResponse(httpInterface, request, "mix response");
        } catch (IOException e) {
            throw new FriendlyException("Could not read mix page.", SUSPICIOUS, e);
        }
    }

    @NotNull
    protected JsonBrowser extractMixPlaylistData(@NotNull JsonBrowser json) {
        return json.get("contents")
            .get("singleColumnWatchNextResults")
            .get("playlist")
            .get("playlist");
    }

    @NotNull
    protected JsonBrowser loadPlaylistResult(@NotNull HttpInterface httpInterface,
                                             @NotNull String playlistId) {
        ClientConfig clientConfig = getBaseClientConfig(httpInterface)
            .withRootField("browseId", "VL" + playlistId)
            .setAttributes(httpInterface);

        HttpPost request = new HttpPost(BROWSE_URL);
        request.setEntity(new StringEntity(clientConfig.toJsonString(), "UTF-8"));

        try {
            return loadJsonResponse(httpInterface, request, "playlist response");
        } catch (IOException e) {
            throw ExceptionTools.toRuntimeException(e);
        }
    }

    @Nullable
    protected String extractPlaylistError(@NotNull JsonBrowser json) {
        JsonBrowser alerts = json.get("alerts");

        if (!alerts.isNull()) {
            for (JsonBrowser alert : alerts.values()) {
                JsonBrowser alertInner = alert.get("alertRenderer");
                String type = alertInner.get("type").text();

                if ("ERROR".equals(type)) {
                    JsonBrowser textObject = alertInner.get("text");
                    String runs = textObject.get("runs").values().stream()
                        .map(run -> run.get("text").text())
                        .collect(Collectors.joining());

                    return DataFormatTools.defaultOnNull(textObject.get("simpleText").text(), runs);
                }
            }
        }

        return null;
    }

    @Nullable
    protected String extractPlaylistName(@NotNull JsonBrowser json) {
        return json.get("header").get("playlistHeaderRenderer").get("title").get("runs").index(0).get("text").text();
    }

    @NotNull
    protected JsonBrowser extractPlaylistVideoList(@NotNull JsonBrowser json) {
        return json.get("contents")
            .get("singleColumnBrowseResultsRenderer")
            .get("tabs")
            .index(0)
            .get("tabRenderer")
            .get("content")
            .get("sectionListRenderer")
            .get("contents")
            .index(0)
            .get("playlistVideoListRenderer");
    }

    @Nullable
    protected String extractPlaylistContinuationToken(@NotNull JsonBrowser videoList) {
        return videoList.get("continuations").index(0).get("nextContinuationData").get("continuation").text();
    }

    @NotNull
    protected JsonBrowser extractPlaylistContinuationVideos(@NotNull JsonBrowser continuationJson) {
        return continuationJson.get("continuationContents").get("playlistVideoListContinuation");
    }

    protected void extractPlaylistTracks(@NotNull JsonBrowser json,
                                         @NotNull List<AudioTrack> tracks,
                                         @NotNull YoutubeAudioSourceManager source) {
        if (!json.get("contents").isNull()) {
            json = json.get("contents");
        }

        if (json.isNull()) {
            return;
        }

        for (JsonBrowser track : json.values()) {
            JsonBrowser item = track.get("playlistVideoRenderer");
            JsonBrowser authorJson = item.get("shortBylineText");

            if (!item.get("isPlayable").isNull() && !authorJson.isNull()) {
                String videoId = item.get("videoId").text();
                JsonBrowser titleField = item.get("title");
                String title = DataFormatTools.defaultOnNull(titleField.get("simpleText").text(), titleField.get("runs").index(0).get("text").text());
                String author = DataFormatTools.defaultOnNull(authorJson.get("runs").index(0).get("text").text(), "Unknown artist");
                long duration = Units.secondsToMillis(item.get("lengthSeconds").asLong(Units.DURATION_SEC_UNKNOWN));
                tracks.add(buildAudioTrack(source, item, title, author, duration, videoId, false));
            }
        }
    }

    @Nullable
    protected AudioTrack extractAudioTrack(@NotNull JsonBrowser json,
                                           @NotNull YoutubeAudioSourceManager source) {

        if (json.isNull() || json.get("lengthText").isNull() || !json.get("unplayableText").isNull()) return null;

        String videoId = json.get("videoId").text();
        JsonBrowser titleJson = !json.get("headline").isNull() ? json.get("headline") : json.get("title");
        String title = DataFormatTools.defaultOnNull(titleJson.get("runs").index(0).get("text").text(), titleJson.get("simpleText").text());
        String author = DataFormatTools.defaultOnNull(
            json.get("longBylineText").get("runs").index(0).get("text").text(),
            json.get("shortBylineText").get("runs").index(0).get("text").text()
        );

        if (author == null) {
            log.debug("Author field is null, client: {}, json: {}", getIdentifier(), json.format());
            author = "Unknown artist";
        }

        JsonBrowser durationJson = json.get("lengthText");
        String durationText = DataFormatTools.defaultOnNull(durationJson.get("runs").index(0).get("text").text(), durationJson.get("simpleText").text());

        long duration = DataFormatTools.durationTextToMillis(durationText);
        return buildAudioTrack(source, json, title, author, duration, videoId, false);
    }

    @Override
    public boolean canHandleRequest(@NotNull String identifier) {
        return !identifier.startsWith(YoutubeAudioSourceManager.MUSIC_SEARCH_PREFIX);
    }

    @Override
    public void setPlaylistPageCount(int playlistPageCount) {
        this.playlistPageCount = playlistPageCount;
    }

    @Override
    public AudioItem loadVideo(@NotNull YoutubeAudioSourceManager source,
                               @NotNull HttpInterface httpInterface,
                               @NotNull String videoId) throws CannotBeLoaded, IOException {
        if (!getOptions().getVideoLoading()) {
            throw new OptionDisabledException("Video loading is disabled for this client");
        }

        JsonBrowser json = loadTrackInfoFromInnertube(source, httpInterface, videoId, null, false);
        JsonBrowser playabilityStatus = json.get("playabilityStatus");
        JsonBrowser videoDetails = json.get("videoDetails");

        String title = videoDetails.get("title").text();
        String author = videoDetails.get("author").text();

        if (author == null) {
            log.debug("Author field is null, client: {}, json: {}", getIdentifier(), json.format());
            author = "Unknown artist";
        }

        TemporalInfo temporalInfo = TemporalInfo.fromRawData(playabilityStatus, videoDetails);
        return buildAudioTrack(source, videoDetails, title, author, temporalInfo.durationMillis, videoId, temporalInfo.isActiveStream);
    }

    @Override
    public AudioItem loadSearch(@NotNull YoutubeAudioSourceManager source,
                                @NotNull HttpInterface httpInterface,
                                @NotNull String searchQuery) {
        if (!getOptions().getSearching()) {
            throw new OptionDisabledException("Searching is disabled for this client");
        }

        JsonBrowser json = loadSearchResults(httpInterface, searchQuery);
        List<AudioTrack> tracks = extractSearchResults(source, json);

        if (tracks.isEmpty()) {
            return AudioReference.NO_TRACK;
        }

        return new BasicAudioPlaylist("Search results for: " + searchQuery, tracks, null, true);
    }

    @Override
    public AudioItem loadMix(@NotNull YoutubeAudioSourceManager source,
                             @NotNull HttpInterface httpInterface,
                             @NotNull String mixId,
                             @Nullable String selectedVideoId) {
        if (!getOptions().getPlaylistLoading()) {
            throw new OptionDisabledException("Mix loading is disabled for this client");
        }

        JsonBrowser json = loadMixResult(httpInterface, mixId, selectedVideoId);
        JsonBrowser playlist = extractMixPlaylistData(json);

        JsonBrowser titleElement = playlist.get("title");
        String title = titleElement.isNull() ? "YouTube mix" : titleElement.text();

        List<AudioTrack> tracks = playlist.get("contents").values().stream()
            .map(item -> extractAudioTrack(item.get("playlistPanelVideoRenderer"), source))
            .filter(Objects::nonNull)
            .collect(Collectors.toList());

        if (tracks.isEmpty()) {

            throw new FriendlyException("Could not find tracks from mix.", SUSPICIOUS, null);
        }

        return new BasicAudioPlaylist(title, tracks, findSelectedTrack(tracks, selectedVideoId), false);
    }

    @Override
    public AudioItem loadPlaylist(@NotNull YoutubeAudioSourceManager source,
                                  @NotNull HttpInterface httpInterface,
                                  @NotNull String playlistId,
                                  @Nullable String selectedVideoId) {
        if (!getOptions().getPlaylistLoading()) {
            throw new OptionDisabledException("Playlist loading is disabled for this client");
        }

        JsonBrowser json = loadPlaylistResult(httpInterface, playlistId);
        String error = extractPlaylistError(json);

        if (error != null) {
            throw new FriendlyException(error, COMMON, null);
        }

        String playlistName = extractPlaylistName(json);

        if (playlistName == null) {
            throw new IllegalStateException("Failed to extract playlist name",
                new RuntimeException("Playlist name was not found, JSON: " + json.format()));
        }

        JsonBrowser playlistVideoList = extractPlaylistVideoList(json);

        List<AudioTrack> tracks = new ArrayList<>();
        extractPlaylistTracks(playlistVideoList, tracks, source);

        String continuationsToken = extractPlaylistContinuationToken(playlistVideoList);
        int currentPageCount = 0;

        while (continuationsToken != null && ++currentPageCount < playlistPageCount) {
            ClientConfig clientConfig = getBaseClientConfig(httpInterface)
                .withRootField("continuation", continuationsToken)
                .setAttributes(httpInterface);

            HttpPost request = new HttpPost(BROWSE_URL);
            request.setEntity(new StringEntity(clientConfig.toJsonString(), "UTF-8"));

            try {
                JsonBrowser continuationJson = loadJsonResponse(httpInterface, request, "playlist response");
                playlistVideoList = extractPlaylistContinuationVideos(continuationJson);
                continuationsToken = extractPlaylistContinuationToken(playlistVideoList);
                extractPlaylistTracks(playlistVideoList, tracks, source);
            } catch (IOException e) {
                throw ExceptionTools.toRuntimeException(e);
            }
        }

        if (tracks.isEmpty()) {

            throw new FriendlyException("Could not find tracks from playlist.", SUSPICIOUS, new RuntimeException("JSON: " + json.format()));
        }

        return new BasicAudioPlaylist(playlistName, tracks, findSelectedTrack(tracks, selectedVideoId), false);
    }

    @Override
    public AudioItem loadSearchMusic(@NotNull YoutubeAudioSourceManager source,
                                     @NotNull HttpInterface httpInterface,
                                     @NotNull String searchQuery) {
        throw new FriendlyException("This client cannot search music", Severity.COMMON,
            new RuntimeException(getIdentifier() + " cannot be used to search music"));
    }
}

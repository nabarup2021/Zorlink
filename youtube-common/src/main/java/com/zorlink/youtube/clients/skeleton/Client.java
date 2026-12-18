package com.zorlink.youtube.clients.skeleton;

import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.tools.JsonBrowser;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.sedmelluq.discord.lavaplayer.track.AudioItem;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackInfo;
import com.zorlink.youtube.CannotBeLoaded;
import com.zorlink.youtube.YoutubeAudioSourceManager;
import com.zorlink.youtube.clients.ClientOptions;
import com.zorlink.youtube.oauth.OauthClient;
import com.zorlink.youtube.track.format.TrackFormats;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import static com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity.COMMON;
import static com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity.SUSPICIOUS;

public interface Client {
    String OAUTH_CLIENT_ATTRIBUTE = "yt-oauth-enabled-client";
    String OAUTH_CLIENT_TYPE_ATTRIBUTE = "yt-oauth-client-type";

    String WATCH_URL = "https://www.youtube.com/watch?v=";
    String API_BASE_URL = "https://youtubei.googleapis.com/youtubei/v1";
    String PLAYER_URL = API_BASE_URL + "/player?prettyPrint=false";
    String SEARCH_URL = API_BASE_URL + "/search?prettyPrint=false";
    String NEXT_URL = API_BASE_URL + "/next?prettyPrint=false";
    String BROWSE_URL = API_BASE_URL + "/browse?prettyPrint=false";

    String MUSIC_API_BASE_URL = "https://music.youtube.com/youtubei/v1";
    String MUSIC_SEARCH_URL = MUSIC_API_BASE_URL + "/search?prettyPrint=false";

    String SEARCH_PARAMS = "EgIQAfABAQ==";
    String MUSIC_SEARCH_PARAMS = "Eg-KAQwIARAAGAAgACgAMABqChADEAQQCRAFEAo=";

    @NotNull
    default PlayabilityStatus getPlayabilityStatus(@NotNull JsonBrowser playabilityStatus,
                                                   boolean throwOnNotOk) throws CannotBeLoaded {
        String status = playabilityStatus.get("status").text();

        if (playabilityStatus.isNull() || status == null) {
            throw new RuntimeException("No playability status block.");
        }

        switch (status) {
            case "OK":
                return PlayabilityStatus.OK;
            case "ERROR":
                String reason = playabilityStatus.get("reason").text();

                throw new FriendlyException(reason, COMMON, null);
            case "UNPLAYABLE":
                String unplayableReason = getUnplayableReason(playabilityStatus);

                if (unplayableReason == null) {

                    throw new FriendlyException("This video is unplayable.", SUSPICIOUS, null);
                }

                if (unplayableReason.contains("Playback on other websites has been disabled by the video owner") && !throwOnNotOk) {
                    return PlayabilityStatus.NON_EMBEDDABLE;
                }

                throw new FriendlyException(unplayableReason, COMMON, null);
            case "LOGIN_REQUIRED":
                String loginReason = playabilityStatus.get("reason").safeText();

                if (loginReason.contains("This video is private")) {
                    throw new CannotBeLoaded(new FriendlyException("This is a private video.", COMMON, null));
                }

                if (loginReason.contains("This video may be inappropriate for some users")) {
                    throw new FriendlyException("This video requires age verification.", SUSPICIOUS, null);
                }

                throw new FriendlyException("This video requires login.", COMMON, null);
            case "CONTENT_CHECK_REQUIRED":
                throw new FriendlyException(getUnplayableReason(playabilityStatus), COMMON, null);
            case "LIVE_STREAM_OFFLINE":
                if (!playabilityStatus.get("errorScreen").get("ypcTrailerRenderer").isNull()) {

                    throw new FriendlyException("This trailer cannot be loaded.", COMMON, null);
                }

                throw new FriendlyException(getUnplayableReason(playabilityStatus), COMMON, null);
            default:
                throw new FriendlyException("This video cannot be viewed anonymously.", COMMON, null);
        }
    }

    @Nullable
    default String getUnplayableReason(@NotNull JsonBrowser statusBlock) {
        JsonBrowser playerErrorMessage = statusBlock.get("errorScreen").get("playerErrorMessageRenderer");

        if (!playerErrorMessage.get("subreason").isNull()) {
            JsonBrowser subreason = playerErrorMessage.get("subreason");

            if (!subreason.get("simpleText").isNull()) {
                return subreason.get("simpleText").text();
            } else if (!subreason.get("runs").isNull() && subreason.get("runs").isList()) {
                return subreason.get("runs").values().stream()
                    .map(item -> item.get("text").text())
                    .collect(Collectors.joining("\n"));
            }
        }

        return statusBlock.get("reason").text();
    }

    @Nullable
    default AudioTrack findSelectedTrack(@NotNull List<AudioTrack> tracks,
                                         @Nullable String selectedVideoId) {
        if (selectedVideoId != null) {
            return tracks.stream().filter(track -> selectedVideoId.equals(track.getIdentifier())).findFirst().orElse(null);
        }

        return null;
    }

    @NotNull
    default URI transformPlaybackUri(@NotNull URI originalUri,
                                     @NotNull URI resolvedPlaybackUri) {
        return resolvedPlaybackUri;
    }

    @NotNull
    default AudioTrack buildAudioTrack(@NotNull YoutubeAudioSourceManager source,
                                       @NotNull JsonBrowser json,
                                       @NotNull String title,
                                       @NotNull String author,
                                       long duration,
                                       @NotNull String videoId,
                                       boolean isStream) {
        AudioTrackInfo info = new AudioTrackInfo(title, author, duration, videoId, isStream, WATCH_URL + videoId);
        return source.buildAudioTrack(info);
    }

    @NotNull
    String getIdentifier();

    @Nullable
    String getPlayerParams();

    @NotNull
    default ClientOptions getOptions() {
        return ClientOptions.DEFAULT;
    }

    boolean canHandleRequest(@NotNull String identifier);

    default boolean supportsFormatLoading() {
        return getOptions().getPlayback();
    }

    default boolean isEmbedded() {
        return false;
    }

    @Nullable
    default OauthClient getOauthClient() {
        return null;
    }

    default boolean requirePlayerScript() {
        return true;
    }

    void setPlaylistPageCount(int count);

    @Nullable
    TrackFormats loadFormats(@NotNull YoutubeAudioSourceManager source,
                             @NotNull HttpInterface httpInterface,
                             @NotNull String videoId) throws CannotBeLoaded, IOException;

    @Nullable
    AudioItem loadVideo(@NotNull YoutubeAudioSourceManager source,
                        @NotNull HttpInterface httpInterface,
                        @NotNull String videoId) throws CannotBeLoaded, IOException;

    @Nullable
    AudioItem loadSearch(@NotNull YoutubeAudioSourceManager source,
                         @NotNull HttpInterface httpInterface,
                         @NotNull String searchQuery) throws CannotBeLoaded, IOException;

    @Nullable
    AudioItem loadSearchMusic(@NotNull YoutubeAudioSourceManager source,
                              @NotNull HttpInterface httpInterface,
                              @NotNull String searchQuery) throws CannotBeLoaded, IOException;

    @Nullable
    AudioItem loadMix(@NotNull YoutubeAudioSourceManager source,
                      @NotNull HttpInterface httpInterface,
                      @NotNull String mixId,
                      @Nullable String selectedVideoId) throws CannotBeLoaded, IOException;

    @Nullable
    AudioItem loadPlaylist(@NotNull YoutubeAudioSourceManager source,
                           @NotNull HttpInterface httpInterface,
                           @NotNull String playlistId,
                           @Nullable String selectedVideoId) throws CannotBeLoaded, IOException;

    enum PlayabilityStatus {
        OK,
        NON_EMBEDDABLE,
        REQUIRES_LOGIN,
        PREMIERE_TRAILER
    }
}

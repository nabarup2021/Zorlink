package com.zorlink.youtube.track.format;

import org.apache.http.entity.ContentType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static com.sedmelluq.discord.lavaplayer.container.Formats.*;

public enum FormatInfo {
    WEBM_OPUS(MIME_AUDIO_WEBM, CODEC_OPUS),
    WEBM_VORBIS(MIME_AUDIO_WEBM, CODEC_VORBIS),
    MP4_AAC_LC(MIME_AUDIO_MP4, CODEC_AAC_LC),
    WEBM_VIDEO_VORBIS(MIME_VIDEO_WEBM, CODEC_VORBIS),
    MP4_VIDEO_AAC_LC(MIME_VIDEO_MP4, CODEC_AAC_LC);

    public final String mimeType;

    public final String codec;

    FormatInfo(String mimeType, String codec) {
        this.mimeType = mimeType;
        this.codec = codec;
    }

    @Nullable
    public static FormatInfo get(@NotNull ContentType contentType) {
        String mimeType = contentType.getMimeType();
        String codec = contentType.getParameter("codecs");

        for (FormatInfo formatInfo : FormatInfo.values()) {
            if (formatInfo.mimeType.equals(mimeType) && formatInfo.codec.equals(codec)) {
                return formatInfo;
            }
        }

        for (FormatInfo formatInfo : FormatInfo.values()) {
            if (formatInfo.mimeType.equals(mimeType) && codec.contains(formatInfo.codec)) {
                return formatInfo;
            }
        }

        return null;
    }
}

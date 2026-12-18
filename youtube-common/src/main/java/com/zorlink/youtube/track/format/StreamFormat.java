package com.zorlink.youtube.track.format;

import org.apache.http.entity.ContentType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.URISyntaxException;

public class StreamFormat {
  private final FormatInfo info;
  private final ContentType type;
  private final int itag;
  private final long bitrate;
  private final long contentLength;
  private final long audioChannels;
  private final String url;
  private final String nParameter;
  private final String signature;
  private final String signatureKey;
  private final boolean defaultAudioTrack;
  private final boolean isDrc;

  public StreamFormat(
      ContentType type,
      int itag,
      long bitrate,
      long contentLength,
      long audioChannels,
      String url,
      String nParameter,
      String signature,
      String signatureKey,
      boolean isDefaultAudioTrack,
      boolean isDrc
  ) {
    this.info = FormatInfo.get(type);
    this.type = type;
    this.itag = itag;
    this.bitrate = bitrate;
    this.contentLength = contentLength;
    this.audioChannels = audioChannels;
    this.url = url;
    this.nParameter = nParameter;
    this.signature = signature;
    this.signatureKey = signatureKey;
    this.defaultAudioTrack = isDefaultAudioTrack;
    this.isDrc = isDrc;
  }

  @Nullable
  public FormatInfo getInfo() {
    return info;
  }

  @NotNull
  public ContentType getType() {
    return type;
  }

  public int getItag() {
    return itag;
  }

  public long getBitrate() {
    return bitrate;
  }

  public long getAudioChannels() {
    return audioChannels;
  }

  @NotNull
  public URI getUrl() {
    try {
      return new URI(url);
    } catch (URISyntaxException e) {
      throw new RuntimeException(e);
    }
  }

  public long getContentLength() {
    return contentLength;
  }

  @Nullable
  public String getNParameter() {
    return nParameter;
  }

  @Nullable
  public String getSignature() {
    return signature;
  }

  @Nullable
  public String getSignatureKey() {
    return signatureKey;
  }

  public boolean isDefaultAudioTrack() {
    return defaultAudioTrack;
  }

  public boolean isDrc() {
    return isDrc;
  }

  @Override
  public String toString() {
    return "YoutubeStreamFormat{" +
        "itag=" + itag +
        ", type=" + type +
        ", bitrate=" + bitrate +
        ", audioChannels=" + audioChannels +
        ", isDrc=" + isDrc +
        ", nParam=" + nParameter +
        ", sigKey=" + signatureKey +
        ", sig=" + signature +
        '}';
  }
}

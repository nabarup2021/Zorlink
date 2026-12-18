package com.zorlink.youtube.cipher;

import com.sedmelluq.discord.lavaplayer.tools.DataFormatTools;
import com.sedmelluq.discord.lavaplayer.tools.ExceptionTools;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpClientTools;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.zorlink.youtube.ExceptionWithResponseBody;
import com.zorlink.youtube.track.format.StreamFormat;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.util.EntityUtils;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public interface CipherManager {

    @NotNull URI resolveFormatUrl(@NotNull HttpInterface httpInterface,
                                  @NotNull String playerScript,
                                  @NotNull StreamFormat format) throws IOException;

    CachedPlayerScript getCachedPlayerScript(@NotNull HttpInterface httpInterface);

    String getTimestamp(HttpInterface httpInterface, String sourceUrl) throws IOException;

    default CachedPlayerScript getPlayerScript(@NotNull HttpInterface httpInterface) {
        synchronized (this) {
            String scriptUrl;
            try (CloseableHttpResponse response = httpInterface.execute(new HttpGet("https://www.youtube.com/embed/"))) {
                HttpClientTools.assertSuccessWithContent(response, "fetch player script (embed)");

                String responseText = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
                scriptUrl = DataFormatTools.extractBetween(responseText, "\"jsUrl\":\"", "\"");

                if (scriptUrl == null) {
                    throw new ExceptionWithResponseBody("no jsUrl found", responseText);
                }
            } catch (IOException e) {
                throw ExceptionTools.toRuntimeException(e);
            }

            try {
                return new CachedPlayerScript(scriptUrl, getTimestamp(httpInterface, scriptUrl));
            } catch (IOException e) {
                throw ExceptionTools.toRuntimeException(e);
            }
        }
    }

    class CachedPlayerScript {
        public final String url;
        public final String signatureTimestamp;
        public final long expireTimestampMs;

        protected CachedPlayerScript(@NotNull String url, @NotNull String signatureTimestamp) {
            this.url = url;
            this.signatureTimestamp = signatureTimestamp;
            this.expireTimestampMs = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1);
        }
    }
}

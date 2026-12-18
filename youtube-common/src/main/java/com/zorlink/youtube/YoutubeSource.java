package com.zorlink.youtube;

import com.zorlink.youtube.clients.Web;
import com.zorlink.youtube.clients.WebEmbedded;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;

public class YoutubeSource {
    private static final Logger log = LoggerFactory.getLogger(YoutubeSource.class);

    public static String VERSION = "Unknown";

    static {
        try (InputStream versionStream = YoutubeSource.class.getResourceAsStream("/yts-version.txt")) {
            if (versionStream != null) {
                byte[] content = new byte[versionStream.available()];
                versionStream.read(content);

                String versionS = new String(content);

                if (!versionS.startsWith("@")) {
                    VERSION = versionS;
                }
            }
        } catch (IOException ignored) {

        }
    }

    public static void setPoTokenAndVisitorData(String poToken, String visitorData) {
        log.debug("Applying pot: {} vd: {} to WEB, WEBEMBEDDED", poToken, visitorData);
        Web.setPoTokenAndVisitorData(poToken, visitorData);
        WebEmbedded.setPoTokenAndVisitorData(poToken, visitorData);
    }
}

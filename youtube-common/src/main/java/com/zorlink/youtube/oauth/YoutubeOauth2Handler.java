package com.zorlink.youtube.oauth;

import com.grack.nanojson.JsonWriter;
import com.sedmelluq.discord.lavaplayer.tools.ExceptionTools;
import com.sedmelluq.discord.lavaplayer.tools.JsonBrowser;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpClientTools;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterfaceManager;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.UUID;

import static com.zorlink.youtube.oauth.OauthConstants.OAUTH_FETCH_CONTEXT_ATTRIBUTE;

public class YoutubeOauth2Handler {
    private static final Logger log = LoggerFactory.getLogger(YoutubeOauth2Handler.class);
    private static int fetchErrorLogCount = 0;

    private final HttpInterfaceManager httpInterfaceManager;
    private final HashMap<OauthClient, OauthToken> tokens;

    public YoutubeOauth2Handler(@NotNull HttpInterfaceManager httpInterfaceManager) {
        this.httpInterfaceManager = httpInterfaceManager;
        this.tokens = new HashMap<>();
    }

    public void initialize(@NotNull OauthClient client) {
        initializeAccessToken(client);
    }

    public void setRefreshToken(@NotNull OauthClient clientType, @NotNull String refreshToken) {
        setRefreshToken(new OauthToken(clientType, refreshToken));
    }

    public void setRefreshToken(@NotNull OauthToken token) {
        refreshAccessToken(token, true);

        tokens.put(token.getClientType(), token);
    }

    public void removeRefreshToken(@NotNull OauthClient client) {
        tokens.remove(client);
    }

    @Nullable
    public OauthToken getToken(@NotNull OauthClient client) {
        return tokens.get(client);
    }

    public boolean isOauthFetchContext(@NotNull HttpClientContext context) {
        return context.removeAttribute(OAUTH_FETCH_CONTEXT_ATTRIBUTE) == Boolean.TRUE;
    }

    private void initializeAccessToken(@NotNull OauthClient client) {
        JsonBrowser response = fetchDeviceCode(client);

        log.debug("fetch device code response: {}", response.format());

        String verificationUrl = response.get("verification_url").text();
        String userCode = response.get("user_code").text();
        String deviceCode = response.get("device_code").text();
        long interval = response.get("interval").asLong(0) * 1000;

        log.info("==================================================");
        log.info("!!! DO NOT AUTHORISE WITH YOUR MAIN ACCOUNT, USE A BURNER !!!");
        log.info("OAUTH INTEGRATION ({}): To give youtube-source access to your account, go to {} and enter code {}", client, verificationUrl, userCode);
        log.info("!!! DO NOT AUTHORISE WITH YOUR MAIN ACCOUNT, USE A BURNER !!!");
        log.info("==================================================");

        Thread pollThread = new Thread(
            () -> pollForToken(client, deviceCode, interval == 0 ? 5000 : interval),
            "youtube-source-token-poller-" + client.name().toLowerCase(Locale.ROOT)
        );
        pollThread.setDaemon(true);
        pollThread.start();
    }

    @NotNull
    public JsonBrowser fetchDeviceCode(@NotNull OauthClient client) {

        String requestJson = JsonWriter.string()
            .object()
                .value("client_id", client.getClientId())
                .value("scope", client.getScopes())
                .value("device_id", UUID.randomUUID().toString().replace("-", ""))
                .value("device_model", client.getDeviceModel())
            .end()
            .done();

        HttpPost request = new HttpPost("https://www.youtube.com/o/oauth2/device/code");
        StringEntity body = new StringEntity(requestJson, ContentType.APPLICATION_JSON);
        request.setEntity(body);

        try (HttpInterface httpInterface = getHttpInterface();
             CloseableHttpResponse response = httpInterface.execute(request)) {
            HttpClientTools.assertSuccessWithContent(response, "device code fetch");
            return JsonBrowser.parse(response.getEntity().getContent());
        } catch (IOException e) {
            throw ExceptionTools.toRuntimeException(e);
        }
    }

    @NotNull
    public JsonBrowser fetchRefreshToken(@NotNull OauthClient client, @NotNull String deviceCode) throws IOException {
        try (HttpInterface httpInterface = getHttpInterface()) {
            return fetchRefreshToken(httpInterface, client, deviceCode);
        }
    }

    @NotNull
    private JsonBrowser fetchRefreshToken(@NotNull HttpInterface httpInterface, @NotNull OauthClient client, @NotNull String deviceCode) throws IOException {

        String requestJson = JsonWriter.string()
            .object()
                .value("client_id", client.getClientId())
                .value("client_secret", client.getClientSecret())
                .value("code", deviceCode)
                .value("grant_type", "http://oauth.net/grant_type/device/1.0")
            .end()
            .done();

        HttpPost request = new HttpPost("https://www.youtube.com/o/oauth2/token");
        StringEntity body = new StringEntity(requestJson, ContentType.APPLICATION_JSON);
        request.setEntity(body);

        try (CloseableHttpResponse response = httpInterface.execute(request)) {
            HttpClientTools.assertSuccessWithContent(response, "oauth2 token fetch");
            JsonBrowser parsed = JsonBrowser.parse(response.getEntity().getContent());
            log.debug("oauth2 token fetch response: {}", parsed.format());
            return parsed;
        } catch (IOException e) {
            throw ExceptionTools.toRuntimeException(e);
        }
    }

    private void pollForToken(@NotNull OauthClient client, @NotNull String deviceCode, long interval) {
        try (HttpInterface httpInterface = getHttpInterface()) {
            while (true) {
                try {
                    JsonBrowser response = fetchRefreshToken(httpInterface, client, deviceCode);

                    if (!response.get("error").isNull()) {
                        String error = response.get("error").text();

                        switch (error) {
                            case "authorization_pending":
                            case "slow_down":
                                Thread.sleep(interval);
                                continue;
                            case "expired_token":
                                log.error("OAUTH INTEGRATION ({}): The device token has expired. OAuth integration has been canceled.", client);
                                break;
                            case "access_denied":
                                log.error("OAUTH INTEGRATION ({}): Account linking was denied. OAuth integration has been canceled.", client);
                                break;
                            default:
                                log.error("Unhandled OAuth2 error: {}", error);
                                break;
                        }

                        return;
                    }

                    String refreshToken = response.get("refresh_token").text();
                    OauthToken token = new OauthToken(client, refreshToken);
                    updateTokens(token, response);
                    log.info("OAUTH INTEGRATION ({}): Token retrieved successfully. Store your refresh token as this can be reused. ({})", client, refreshToken);
                    return;
                } catch (InterruptedException | RuntimeException e) {
                    log.error("Failed to fetch OAuth2 token response", e);
                }
            }
        } catch (IOException e) {
            log.error("Failed to acquire HTTP interface for token polling", e);
        }
    }

    public void refreshAccessToken(@NotNull OauthToken token, boolean force) {
        log.debug("Refreshing access token (force: {})", force);

        if (!token.shouldRefresh() && !force) {
            log.debug("Access token does not need to be refreshed yet.");
            return;
        }

        synchronized (this) {
            if (!token.shouldRefresh() && !force) {
                log.debug("Access token does not need to be refreshed yet.");
                return;
            }

            JsonBrowser json = createNewAccessToken(token);
            updateTokens(token, json);
            log.info("YouTube access token refreshed successfully");

            log.debug("YouTube access token is {} and refresh token is {}. Access token expires in {} seconds.", token.getAccessToken(), token.getRefreshToken(), json.get("expires_in").asLong(300));
        }
    }

    public JsonBrowser createNewAccessToken(@NotNull OauthToken token) {
        OauthClient client = token.getClientType();

        String requestJson = JsonWriter.string()
            .object()
                .value("client_id", client.getClientId())
                .value("client_secret", client.getClientSecret())
                .value("refresh_token", token.getRefreshToken())
                .value("grant_type", "refresh_token")
            .end()
            .done();

        HttpPost request = new HttpPost("https://www.youtube.com/o/oauth2/token");
        StringEntity entity = new StringEntity(requestJson, ContentType.APPLICATION_JSON);
        request.setEntity(entity);

        try (HttpInterface httpInterface = getHttpInterface();
             CloseableHttpResponse response = httpInterface.execute(request)) {
            HttpClientTools.assertSuccessWithContent(response, "oauth2 token fetch");
            JsonBrowser parsed = JsonBrowser.parse(response.getEntity().getContent());

            if (!parsed.get("error").isNull()) {
                throw new RuntimeException("Refreshing access token returned error " + parsed.get("error").text());
            }

            return parsed;
        } catch (IOException e) {
            throw ExceptionTools.toRuntimeException(e);
        }
    }

    private void updateTokens(@NotNull OauthToken token, @NotNull JsonBrowser json) {
        JsonBrowser newRefreshToken = json.get("refresh_token");

        long tokenLifespan = json.get("expires_in").asLong(300);
        String tokenType = json.get("token_type").text();
        String accessToken = json.get("access_token").text();
        String refreshToken = newRefreshToken.isNull() ? token.getRefreshToken() : newRefreshToken.text();
        long tokenExpires = System.currentTimeMillis() + (tokenLifespan * 1000) - 60000;

        token.setAccessToken(accessToken, tokenType, tokenExpires);

        log.debug("OAuth access token is {} and refresh token is {}. Access token expires in {} seconds.", accessToken, refreshToken, tokenLifespan);
    }

    public void applyToken(@NotNull HttpUriRequest request, @NotNull OauthClient client) {
        OauthToken token = getToken(client);

        if (token == null) {
            return;
        }

        if (token.shouldRefresh()) {
            log.debug("Access token has expired, refreshing...");

            try {
                refreshAccessToken(token, false);
            } catch (Throwable t) {
                if (++fetchErrorLogCount <= 3) {

                    log.error("Refreshing YouTube access token failed", t);
                } else {
                    log.debug("Refreshing YouTube access token failed", t);
                }

                token.deferTokenRefresh();
                return;
            }

            fetchErrorLogCount = 0;
        }

        if (token.isValid()) {
            String headerValue = String.format("%s %s", token.getTokenType(), token.getAccessToken());
            log.debug("Using oauth authorization header with value \"{}\"", headerValue);
            request.setHeader("Authorization", headerValue);
        }
    }

    public void applyToken(@NotNull HttpUriRequest request, @NotNull String token) {
        request.setHeader("Authorization", String.format("%s %s", "Bearer", token));
    }

    @NotNull
    private HttpInterface getHttpInterface() {
        HttpInterface httpInterface = httpInterfaceManager.getInterface();
        httpInterface.getContext().setAttribute(OAUTH_FETCH_CONTEXT_ATTRIBUTE, true);
        return httpInterface;
    }
}

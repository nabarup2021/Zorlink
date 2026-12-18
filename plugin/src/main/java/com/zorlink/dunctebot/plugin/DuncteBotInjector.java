package com.zorlink.dunctebot.plugin;

import com.zorlink.dunctebot.sourcemanagers.clypit.ClypitAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.elgato.streamdeck.StreamDeckAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.getyarn.GetyarnAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.mixcloud.MixcloudAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.ocremix.OCRemixAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.pixeldrain.PixeldrainAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.pornhub.PornHubAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.reddit.RedditAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.soundgasm.SoundGasmAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.speech.SpeechAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.tiktok.TikTokAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.tumblr.TumblrAudioSourceManager;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import dev.arbjerg.lavalink.api.AudioPlayerManagerConfiguration;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;

import static java.util.Map.entry;

@Service
public class DuncteBotInjector implements AudioPlayerManagerConfiguration {
    private final Logger logger = LoggerFactory.getLogger(DuncteBotInjector.class);
    private final Map<String, SourceManagerInfo> sourceManagers;

    public DuncteBotInjector(DuncteBotConfig config, DuncteBotConfig.Sources sourcesConfig, DuncteBotConfig.Tumblr tumblrConfig) {

        this.sourceManagers = Map.ofEntries(
                entry("yarn", new SourceManagerInfo(sourcesConfig::isGetyarn, GetyarnAudioSourceManager::new)),
                entry("clypit", new SourceManagerInfo(sourcesConfig::isClypit, ClypitAudioSourceManager::new)),
                entry("PornHub", new SourceManagerInfo(sourcesConfig::isPornhub, PornHubAudioSourceManager::new)),
                entry("Reddit", new SourceManagerInfo(sourcesConfig::isReddit, RedditAudioSourceManager::new)),
                entry("OC Remix", new SourceManagerInfo(sourcesConfig::isOcremix, OCRemixAudioSourceManager::new)),
                entry("TikTok", new SourceManagerInfo(sourcesConfig::isTiktok, TikTokAudioSourceManager::new)),
                entry("Mixcloud", new SourceManagerInfo(sourcesConfig::isMixcloud, MixcloudAudioSourceManager::new)),
                entry("Soundgasm", new SourceManagerInfo(sourcesConfig::isSoundgasm, SoundGasmAudioSourceManager::new)),
                entry("Elgato (.streamDeckAudio)", new SourceManagerInfo(sourcesConfig::isElgato, StreamDeckAudioSourceManager::new)),
                entry("pixeldrain", new SourceManagerInfo(sourcesConfig::isPixeldrain, PixeldrainAudioSourceManager::new)),
                entry("Text To Speech", new SourceManagerInfo(sourcesConfig::isTts, () -> {
                    final String lang = Objects.requireNonNullElse(config.getTtsLanguage(), "en-AU");

                    logger.info("TTS language is: {}", lang);

                    return new SpeechAudioSourceManager(lang);
                })),
                entry("Tumblr", new SourceManagerInfo(
                        sourcesConfig::isTumblr,
                        () -> new TumblrAudioSourceManager(tumblrConfig.getConsumerKey(), tumblrConfig.getSecretKey())
                ))
        );
    }

    @NotNull
    @Override
    public AudioPlayerManager configure(@NotNull AudioPlayerManager manager) {

        for (var entry : this.sourceManagers.entrySet()) {
            final var info = entry.getValue();

            if (info.configSupplier().getAsBoolean()) {
                logger.info("Registering {} audio source manager", entry.getKey());
                manager.registerSourceManager(info.supplier().get());
            } else {
                logger.info("{} audio source manager is disabled, skipping it", entry.getKey());
            }
        }

        return manager;
    }
}

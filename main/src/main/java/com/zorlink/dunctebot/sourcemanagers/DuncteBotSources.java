/*
 * Copyright 2021 Duncan "duncte123" Sterken
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */

package com.zorlink.dunctebot.sourcemanagers;

import com.zorlink.dunctebot.sourcemanagers.clypit.ClypitAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.getyarn.GetyarnAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.mixcloud.MixcloudAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.ocremix.OCRemixAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.pornhub.PornHubAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.reddit.RedditAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.soundgasm.SoundGasmAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.speech.SpeechAudioSourceManager;
import com.zorlink.dunctebot.sourcemanagers.tiktok.TikTokAudioSourceManager;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.source.youtube.YoutubeAudioSourceManager;

public class DuncteBotSources {

    public static void registerAll(AudioPlayerManager playerManager, String speechLanguage) {
        playerManager.registerSourceManager(new GetyarnAudioSourceManager());
        playerManager.registerSourceManager(new ClypitAudioSourceManager());
        playerManager.registerSourceManager(new SpeechAudioSourceManager(speechLanguage));
        playerManager.registerSourceManager(new PornHubAudioSourceManager());
        playerManager.registerSourceManager(new RedditAudioSourceManager());
        playerManager.registerSourceManager(new OCRemixAudioSourceManager());
        playerManager.registerSourceManager(new TikTokAudioSourceManager());
        playerManager.registerSourceManager(new MixcloudAudioSourceManager());
        playerManager.registerSourceManager(new SoundGasmAudioSourceManager());
    }

    public static void registerDuncteBot(AudioPlayerManager playerManager, String speechLanguage, int playlistPageCount) {
        final YoutubeAudioSourceManager youtubeSource = playerManager.source(YoutubeAudioSourceManager.class);
        youtubeSource.setPlaylistPageCount(playlistPageCount);

        playerManager.registerSourceManager(new GetyarnAudioSourceManager());
        playerManager.registerSourceManager(new ClypitAudioSourceManager());
        playerManager.registerSourceManager(new SpeechAudioSourceManager(speechLanguage));
        playerManager.registerSourceManager(new PornHubAudioSourceManager());
        playerManager.registerSourceManager(new RedditAudioSourceManager());
        playerManager.registerSourceManager(new OCRemixAudioSourceManager());
        playerManager.registerSourceManager(new TikTokAudioSourceManager());
        playerManager.registerSourceManager(new SoundGasmAudioSourceManager());
    }
}

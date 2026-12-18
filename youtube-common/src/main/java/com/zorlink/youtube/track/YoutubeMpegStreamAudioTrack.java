package com.zorlink.youtube.track;

import com.sedmelluq.discord.lavaplayer.container.mpeg.MpegAudioTrack;
import com.sedmelluq.discord.lavaplayer.container.mpeg.MpegFileLoader;
import com.sedmelluq.discord.lavaplayer.container.mpeg.MpegTrackConsumer;
import com.sedmelluq.discord.lavaplayer.container.mpeg.reader.MpegFileTrackProvider;
import com.sedmelluq.discord.lavaplayer.tools.DataFormatTools;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.sedmelluq.discord.lavaplayer.tools.io.SeekableInputStream;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackInfo;
import com.sedmelluq.discord.lavaplayer.track.playback.AudioProcessingContext;
import com.sedmelluq.discord.lavaplayer.track.playback.LocalAudioTrackExecutor;
import org.apache.http.HttpStatus;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.utils.URIBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static com.sedmelluq.discord.lavaplayer.tools.FriendlyException.Severity.SUSPICIOUS;
import static com.sedmelluq.discord.lavaplayer.tools.Units.CONTENT_LENGTH_UNKNOWN;

public class YoutubeMpegStreamAudioTrack extends MpegAudioTrack {
    private static final Logger log = LoggerFactory.getLogger(YoutubeMpegStreamAudioTrack.class);
    private static final RequestConfig streamingRequestConfig = RequestConfig.custom()
        .setSocketTimeout(3000)
        .setConnectionRequestTimeout(3000)
        .setConnectTimeout(3000)
        .build();
    private static final long EMPTY_RETRY_THRESHOLD_MS = 400;
    private static final long EMPTY_RETRY_INTERVAL_MS = 50;
    private static final long MAX_REWIND_TIME = 43200;

    private final HttpInterface httpInterface;
    private final TrackState state;

    public YoutubeMpegStreamAudioTrack(AudioTrackInfo trackInfo,
                                       HttpInterface httpInterface,
                                       URI signedUrl) {
        super(trackInfo, null);

        this.httpInterface = httpInterface;
        this.state = new TrackState(signedUrl);

        httpInterface.getContext().setRequestConfig(streamingRequestConfig);
        updateGlobalSequence();
    }

    @Override
    public void process(LocalAudioTrackExecutor localExecutor) {
        localExecutor.executeProcessingLoop(() -> execute(localExecutor), this::seek);
    }

    @Override
    public void setPosition(long position) {
        state.seeking = true;
        updateGlobalSequence();
        getActiveExecutor().setPosition(position);
    }

    @Override
    public long getDuration() {
        return TimeUnit.SECONDS.toMillis(state.globalSequence * TimeUnit.MILLISECONDS.toSeconds(state.globalSequenceDuration));
    }

    @Override
    public long getPosition() {
        if (state.absoluteSequence == null) {
            return super.getPosition();
        }

        return TimeUnit.SECONDS.toMillis(state.absoluteSequence * TimeUnit.MILLISECONDS.toSeconds(state.globalSequenceDuration));
    }

    private void updateGlobalSequence() {
        try (YoutubePersistentHttpStream stream = new YoutubePersistentHttpStream(httpInterface, state.initialUrl, CONTENT_LENGTH_UNKNOWN)) {
            MpegFileLoader file = new MpegFileLoader(stream);
            file.parseHeaders();

            SequenceInfo sequenceInfo = extractAbsoluteSequenceFromEvent(file.getLastEventMessage());

            if (sequenceInfo != null) {
                state.globalSequence = sequenceInfo.sequence;
                state.globalSequenceDuration = sequenceInfo.duration;
            }
        } catch (IOException ignored) {

        }
    }

    private void execute(LocalAudioTrackExecutor localExecutor) throws InterruptedException {
        if (!trackInfo.isStream && state.absoluteSequence == null) {
            state.absoluteSequence = 0L;
        }

        try {
            while (!state.finished) {
                processNextSegmentWithRetry(localExecutor);
                state.relativeSequence++;
                state.globalSequence++;
            }
        } finally {
            if (state.trackConsumer != null && !state.seeking) {
                state.trackConsumer.close();
            } else {
                state.seeking = false;
            }
        }
    }

    private void seek(long timecode) {
        long seconds = TimeUnit.MILLISECONDS.toSeconds(timecode);

        if (seconds > state.globalSequence) {
            seconds = state.globalSequence;
        } else if (state.globalSequence - seconds > MAX_REWIND_TIME) {
            seconds = state.globalSequence - MAX_REWIND_TIME;
        }

        state.absoluteSequence = seconds - 1;
    }

    private void processNextSegmentWithRetry(
        LocalAudioTrackExecutor localExecutor
    ) throws InterruptedException {
        if (processNextSegment(localExecutor)) {
            return;
        }

        long waitStart = System.currentTimeMillis();
        long iterationStart = waitStart;

        while (!processNextSegment(localExecutor)) {

            if (iterationStart - waitStart >= EMPTY_RETRY_THRESHOLD_MS) {
                state.finished = true;
                break;
            } else {
                Thread.sleep(EMPTY_RETRY_INTERVAL_MS);
                iterationStart = System.currentTimeMillis();
            }
        }
    }

    private boolean processNextSegment(
        LocalAudioTrackExecutor localExecutor
    ) throws InterruptedException {
        URI segmentUrl = getNextSegmentUrl(state);

        log.debug("Segment URL: {}", segmentUrl.toString());

        try (YoutubePersistentHttpStream stream = new YoutubePersistentHttpStream(httpInterface, segmentUrl, CONTENT_LENGTH_UNKNOWN)) {
            if (stream.checkStatusCode() == HttpStatus.SC_NO_CONTENT || stream.getContentLength() == 0) {
                return false;
            }

            state.redirectUrl = httpInterface.getFinalLocation();

            processSegmentStream(stream, localExecutor.getProcessingContext(), state);

            stream.releaseConnection();
        } catch (IOException e) {

            return false;
        }

        return true;
    }

    private void processSegmentStream(SeekableInputStream stream, AudioProcessingContext context, TrackState state) throws InterruptedException, IOException {
        MpegFileLoader file = new MpegFileLoader(stream);
        file.parseHeaders();

        if (!trackInfo.isStream) {
            state.absoluteSequence++;
        } else {
            SequenceInfo sequenceInfo = extractAbsoluteSequenceFromEvent(file.getLastEventMessage());

            if (sequenceInfo != null) {
                state.absoluteSequence = sequenceInfo.sequence;
            }
        }

        if (state.trackConsumer == null) {
            state.trackConsumer = loadAudioTrack(file, context);
        }

        MpegFileTrackProvider fileReader = file.loadReader(state.trackConsumer);
        if (fileReader == null) {
            throw new FriendlyException("Unknown MP4 format.", SUSPICIOUS, null);
        }

        fileReader.provideFrames();
    }

    private URI getNextSegmentUrl(TrackState state) {
        URIBuilder builder = new URIBuilder(state.redirectUrl == null ? state.initialUrl : state.redirectUrl)
            .setParameter("rn", String.valueOf(state.relativeSequence))
            .setParameter("rbuf", "0");

        if (state.absoluteSequence != null) {
            builder.setParameter("sq", String.valueOf(state.absoluteSequence + 1));
        }

        try {
            return builder.build();
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
    }

    private SequenceInfo extractAbsoluteSequenceFromEvent(byte[] data) {
        if (data == null) {
            return null;
        }

        String message = new String(data, StandardCharsets.UTF_8);
        String sequence = DataFormatTools.extractBetween(message, "Sequence-Number: ", "\r\n");
        String duration = DataFormatTools.extractBetween(message, "Target-Duration-Us: ", "\r\n");

        if (sequence != null && duration != null) {
            return new SequenceInfo(Long.parseLong(sequence), TimeUnit.MICROSECONDS.toMillis(Long.parseLong(duration)));
        }

        return null;
    }

    private static class TrackState {
        private long globalSequenceDuration;
        private long globalSequence;
        private long relativeSequence;
        private Long absoluteSequence;
        private MpegTrackConsumer trackConsumer;
        private boolean finished;
        private boolean seeking;
        private URI redirectUrl;
        private final URI initialUrl;

        public TrackState(URI initialUrl) {
            this.initialUrl = initialUrl;
        }
    }

    private static class SequenceInfo {
        private final long sequence;
        private final long duration;

        public SequenceInfo(long sequence, long duration) {
            this.sequence = sequence;
            this.duration = duration;
        }
    }
}

package thomas.musicapi.service;

import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class FFmpegService {
    public Long getAudioDuration(String audioFileURL) throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder("ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", audioFileURL);
        Process process = processBuilder.start();

        String durationString = new String(process.getInputStream().readAllBytes());
        return (long)Math.ceil(Double.parseDouble(durationString) * 1000);
    }
}

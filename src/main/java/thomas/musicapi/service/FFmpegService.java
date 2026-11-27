package thomas.musicapi.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;

@Service
public class FFmpegService {
    public Long getAudioDuration(String audioFileURL) throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder("ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", audioFileURL);
        Process process = processBuilder.start();

        String durationString = new String(process.getInputStream().readAllBytes());

        int exit = process.waitFor();
        return (long)Math.ceil(Double.parseDouble(durationString) * 1000);
    }
}

package thomas.musicapi.dto;

import jakarta.validation.constraints.NotBlank;

public record UploadMusicRequest(
        @NotBlank(message = "music title is required") String title) {
}

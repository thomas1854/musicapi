package thomas.musicapi.dto;

public record UpdatePlaylistRequest(
        String title,
        String description
) {
}

package thomas.musicapi.model;

import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record MusicLikeId(Long userId, Long musicId) implements Serializable {
}

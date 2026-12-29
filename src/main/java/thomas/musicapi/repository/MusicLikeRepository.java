package thomas.musicapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import thomas.musicapi.model.MusicLike;
import thomas.musicapi.model.MusicLikeId;

public interface MusicLikeRepository extends JpaRepository<MusicLike, MusicLikeId> {
    long countByMusicMusicId(Long musicId);
}

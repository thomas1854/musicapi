package thomas.musicapi.service;

import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import thomas.musicapi.exception.ResourceNotFoundException;
import thomas.musicapi.model.Music;
import thomas.musicapi.model.MusicLike;
import thomas.musicapi.model.MusicLikeId;
import thomas.musicapi.model.User;
import thomas.musicapi.repository.MusicLikeRepository;
import thomas.musicapi.repository.MusicRepository;
import thomas.musicapi.repository.UserRepository;

@Service
public class MusicLikeService {
    private final MusicLikeRepository musicLikeRepository;
    private final MusicRepository musicRepository;
    private final UserRepository userRepository;

    public MusicLikeService(MusicLikeRepository musicLikeRepository, MusicRepository musicRepository, UserRepository userRepository) {
        this.musicLikeRepository = musicLikeRepository;
        this.musicRepository = musicRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void like(Long musicId, Long userId) {
        MusicLikeId musicLikeId = new MusicLikeId(userId, musicId);
        if (musicLikeRepository.existsById((musicLikeId)))
            return;
        if (!musicRepository.existsById((musicId)))
            throw new ResourceNotFoundException("Music not found");
        User user = userRepository.getReferenceById(userId);
        Music music = musicRepository.getReferenceById(musicId);
        musicLikeRepository.save(new MusicLike(user, music));
    }

    @Transactional
    public void unlike(Long musicId, Long userId)
    {
        musicLikeRepository.deleteById(new MusicLikeId(userId, musicId));
    }
}

package thomas.musicapi.service;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import thomas.musicapi.exception.ResourceNotFoundException;
import thomas.musicapi.model.Music;
import thomas.musicapi.repository.MusicRepository;

@Service
public class MusicCacheService {
    private final MusicRepository musicRepository;

    public MusicCacheService(MusicRepository musicRepository) {
        this.musicRepository = musicRepository;
    }

    @Cacheable(value = "musics", key = "#id")
    public Music getMusicById(Long id) {
        return musicRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Music not found"));
    }
}

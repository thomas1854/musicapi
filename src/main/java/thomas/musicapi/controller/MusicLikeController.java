package thomas.musicapi.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import thomas.musicapi.service.MusicLikeService;

@RestController
@RequestMapping("/musics")
public class MusicLikeController {
    private final MusicLikeService musicLikeService;

    public MusicLikeController(MusicLikeService musicLikeService) {
        this.musicLikeService = musicLikeService;
    }

    @PutMapping("/{musicId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void like(@PathVariable Long musicId, @AuthenticationPrincipal(expression = "userId") Long userId)
    {
        musicLikeService.like(musicId, userId);
    }

    @DeleteMapping("/{musicId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlike(@PathVariable Long musicId, @AuthenticationPrincipal(expression = "userId") Long userId)
    {
        musicLikeService.unlike(musicId, userId);
    }
}

package thomas.musicapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import thomas.musicapi.dto.AddDeleteMusicPlaylistRequest;
import thomas.musicapi.dto.CreatePlaylistRequest;
import thomas.musicapi.dto.UpdatePlaylistRequest;
import thomas.musicapi.model.Playlist;
import thomas.musicapi.service.PlaylistService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/playlists")
public class PlaylistController {
    private final PlaylistService playlistService;

    public PlaylistController(PlaylistService playlistService) {
        this.playlistService = playlistService;
    }

    @PostMapping("")
    Playlist createPlaylist(@RequestBody CreatePlaylistRequest createPlayListRequest, @AuthenticationPrincipal(expression = "user") String username) {
        return playlistService.createPlaylist(createPlayListRequest, username);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<?> deletePlaylist(@PathVariable Long id, @AuthenticationPrincipal(expression = "user") String username) {
        playlistService.deletePlaylist(id, username);
        return ResponseEntity.ok().body(Map.of("message", "Playlist deleted successfully"));
    }

    @GetMapping("")
    List<Playlist> getAllPlaylists()
    {
        return playlistService.getAllPlaylist();
    }

    @GetMapping("/{id}")
    Playlist getPlaylist(@PathVariable Long id)
    {
        return playlistService.getPlaylist(id);
    }

    @PatchMapping("/{id}")
    Playlist updatePlaylist(@PathVariable Long id, @RequestBody UpdatePlaylistRequest updatePlaylistRequest, @AuthenticationPrincipal(expression = "user") String username)
    {
        return playlistService.updatePlaylist(id, updatePlaylistRequest, username);
    }

    @PostMapping("/{playlistId}")
    ResponseEntity<Map<String, String>> addMusicPlaylist(@PathVariable Long playlistId, @RequestBody AddDeleteMusicPlaylistRequest addDeleteMusicPlaylistRequest, @AuthenticationPrincipal(expression = "username") String username)
    {
        playlistService.addMusicPlaylist(playlistId, addDeleteMusicPlaylistRequest, username);
        return ResponseEntity.ok().body(Map.of("message", "Musics added to playlist successfully"));
    }

    @DeleteMapping("/{playlistId}/musics")
    ResponseEntity<Map<String, String>> deleteMusicPlaylist(@PathVariable Long playlistId, @RequestBody AddDeleteMusicPlaylistRequest addDeleteMusicPlaylistRequest, @AuthenticationPrincipal(expression = "username") String username)
    {
        playlistService.deleteMusicPlaylist(playlistId, addDeleteMusicPlaylistRequest, username);
        return ResponseEntity.ok().body(Map.of("message", "Musics deleted from playlist successfully"));
    }
}

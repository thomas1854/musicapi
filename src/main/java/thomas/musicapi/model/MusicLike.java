package thomas.musicapi.model;

import jakarta.persistence.*;

@Entity
@Table(name = "music_likes")
public class MusicLike {
    @EmbeddedId
    private MusicLikeId musicLikeId;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @MapsId("musicId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "music_id")
    private Music music;

    protected MusicLike(){}

    public MusicLike(User user, Music music)
    {
        this.musicLikeId = new MusicLikeId(user.getUserId(), music.getMusicId());
        this.user = user;
        this.music = music;
    }
}

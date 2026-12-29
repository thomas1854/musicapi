package thomas.musicapi.service;

import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import thomas.musicapi.dto.UpdateMusicRequest;
import thomas.musicapi.dto.UploadMusicRequest;
import thomas.musicapi.exception.ResourceAccessDeniedException;
import thomas.musicapi.exception.ResourceNotFoundException;
import thomas.musicapi.model.Music;
import thomas.musicapi.model.User;
import thomas.musicapi.repository.MusicRepository;
import thomas.musicapi.repository.UserRepository;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class MusicService {
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final UserRepository userRepository;
    private final MusicRepository musicRepository;
    private final FFmpegService ffmpegService;
    private final MusicCacheService musicCacheService;

    @Value("${music.bucket}")
    String bucket;

    public MusicService(S3Client s3Client, UserRepository userRepository, MusicRepository musicRepository, FFmpegService ffmpegService, S3Presigner s3Presigner, MusicCacheService musicCacheService) {
        this.s3Client = s3Client;
        this.userRepository = userRepository;
        this.musicRepository = musicRepository;
        this.ffmpegService = ffmpegService;
        this.s3Presigner = s3Presigner;
        this.musicCacheService = musicCacheService;
    }

    private String getPresignedURL(String storageKey)
    {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .build();

        GetObjectPresignRequest presignRequest =
                GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(30))
                        .getObjectRequest(getObjectRequest)
                        .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    private Music uploadMusicRequestToMusic(UploadMusicRequest uploadMusicRequest, MultipartFile multipartFile, User user, String storageKey) throws IOException, InterruptedException {
        Long duration = ffmpegService.getAudioDuration(getPresignedURL(storageKey));
        return new Music(uploadMusicRequest.title(), multipartFile.getOriginalFilename(), storageKey, multipartFile.getContentType(), multipartFile.getSize(), duration, user);
    }

    public Music uploadMusic(UploadMusicRequest uploadMusicRequest, MultipartFile multipartFile, String username) throws IOException, InterruptedException {
        String content = multipartFile.getContentType();
        if (content == null || !content.startsWith("audio/"))
            throw new IllegalArgumentException("File must be audio");

        if (username == null)
            throw new UsernameNotFoundException("Authentication required");

        User user = userRepository.findByUsername(username);

        String storageKey = UUID.randomUUID() + "_" + multipartFile.getOriginalFilename();
        PutObjectRequest putObjectRequest = PutObjectRequest.builder().bucket(bucket).key(storageKey).contentType(multipartFile.getContentType()).build();
        s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(multipartFile.getInputStream(), multipartFile.getSize()));

        Music music = uploadMusicRequestToMusic(uploadMusicRequest, multipartFile, user, storageKey);
        return musicRepository.save(music);
    }

    @CacheEvict(value = "musics", key = "#id")
    public void deleteMusic(Long id, String username) {
        Music music = musicRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Music not found"));

        if (username == null)
            throw new UsernameNotFoundException("Authentication required");

        if (!music.getUser().getUsername().equals(username))
            throw new ResourceAccessDeniedException("You do not have access to delete this resource");

        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(music.getStorageKey())
                .build();

        s3Client.deleteObject(request);
        musicRepository.delete(music);
    }

    @Transactional
    @CacheEvict(value = "musics", key = "#id")
    public Music updateMusic(Long id, UpdateMusicRequest updateMusicRequest, MultipartFile multipartFile, String username) throws IOException, InterruptedException {
        Music music = musicRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Music not found"));

        if (username == null)
            throw new UsernameNotFoundException("Authentication required");

        if (!music.getUser().getUsername().equals(username))
            throw new ResourceAccessDeniedException("You do not have access to update this resource");

        if (updateMusicRequest != null && updateMusicRequest.title() != null)
            music.setTitle(updateMusicRequest.title());

        if (multipartFile != null) {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(music.getStorageKey())
                    .build();
            s3Client.deleteObject(request);

            String newStorageKey = UUID.randomUUID() + "_" + multipartFile.getOriginalFilename();
            PutObjectRequest putObjectRequest = PutObjectRequest.builder().bucket(bucket).key(newStorageKey).contentType(multipartFile.getContentType()).build();
            s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(multipartFile.getInputStream(), multipartFile.getSize()));

            music.setStorageKey(newStorageKey);
            music.setFileSize(multipartFile.getSize());
            music.setDuration(ffmpegService.getAudioDuration(getPresignedURL(newStorageKey)));
            music.setMimeType(multipartFile.getContentType());
            music.setFileName(multipartFile.getOriginalFilename());
        }
        return music;
    }

    public List<Music> getAllMusic() {
        return musicRepository.findAll();
    }

    public Music getMusicById(Long id) {
        return musicCacheService.getMusicById(id);
    }

    public ResponseInputStream<GetObjectResponse> streamingResponseBody(int startByte, int endByte, Long musicId) {
        Music music = getMusicById(musicId);
        GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(bucket).key(music.getStorageKey()).range("bytes=" + startByte + "-" + endByte).build();
        return s3Client.getObject(getObjectRequest);
    }
}

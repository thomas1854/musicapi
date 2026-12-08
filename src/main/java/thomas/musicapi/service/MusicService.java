package thomas.musicapi.service;

import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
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

import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
        Music music = new Music();
        music.setTitle(uploadMusicRequest.title());
        music.setUser(user);
        music.setCreatedAt(LocalDateTime.now());
        music.setUpdatedAt(LocalDateTime.now());
        music.setStorageKey(storageKey);
        music.setFileSize(multipartFile.getSize());
        music.setDuration(ffmpegService.getAudioDuration(getPresignedURL(storageKey)));
        music.setMimeType(multipartFile.getContentType());
        music.setFileName(multipartFile.getOriginalFilename());
        return music;
    }

    public Music uploadMusic(UploadMusicRequest uploadMusicRequest, MultipartFile multipartFile) throws IOException, InterruptedException {
        String content = multipartFile.getContentType();
        if (content == null || !content.startsWith("audio/"))
            throw new IllegalArgumentException("File must be audio");
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null)
            throw new UsernameNotFoundException("Authentication required");
        User user = userRepository.findByUsername(authentication.getName());

        String storageKey = UUID.randomUUID() + "_" + multipartFile.getOriginalFilename();
        PutObjectRequest putObjectRequest = PutObjectRequest.builder().bucket(bucket).key(storageKey).contentType(multipartFile.getContentType()).build();
        s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(multipartFile.getInputStream(), multipartFile.getSize()));

        Music music = uploadMusicRequestToMusic(uploadMusicRequest, multipartFile, user, storageKey);
        return musicRepository.save(music);
    }

    @CacheEvict(value = "musics", key = "#id")
    public void deleteMusic(Long id) {
        Music music = musicRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Music not found"));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null)
            throw new UsernameNotFoundException("Authentication required");

        if (!music.getUser().getUsername().equals(authentication.getName()))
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
    public Music updateMusic(Long id, UpdateMusicRequest updateMusicRequest, MultipartFile multipartFile) throws IOException, InterruptedException {
        Music music = musicRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Music not found"));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null)
            throw new UsernameNotFoundException("Authentication required");

        if (!music.getUser().getUsername().equals(authentication.getName()))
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

        music.setUpdatedAt(LocalDateTime.now());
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

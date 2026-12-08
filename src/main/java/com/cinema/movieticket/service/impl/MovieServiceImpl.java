package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.MovieDTO;
import com.cinema.movieticket.entity.Movie;
import com.cinema.movieticket.repository.MovieRepository;
import com.cinema.movieticket.service.MovieService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MovieServiceImpl implements MovieService {

    private final MovieRepository movieRepository;

    // Đường dẫn tương đối đến thư mục lưu ảnh poster trong src/main/resources/static
    private static final String POSTER_DIR = "src/main/resources/static/images/posters";
    // Đường dẫn URL tương đối để hiển thị ảnh trong browser
    private static final String POSTER_URL_PREFIX = "/images/posters/";

    @Override
    public Page<Movie> findMovies(String keyword, String status, Pageable pageable) {
        if (StringUtils.hasText(keyword) && StringUtils.hasText(status)) {
            return movieRepository.findByTitleContainingIgnoreCaseAndStatus(keyword, status, pageable);
        } else if (StringUtils.hasText(keyword)) {
            return movieRepository.findByTitleContainingIgnoreCase(keyword, pageable);
        } else if (StringUtils.hasText(status)) {
            return movieRepository.findByStatus(status, pageable);
        }
        return movieRepository.findAll(pageable);
    }

    @Override
    public Movie findById(Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid movie Id:" + id));
    }

    @Override
    @Transactional
    public void saveMovie(MovieDTO dto) {
        Movie movie = new Movie();
        if (dto.getId() != null) {
            movie = findById(dto.getId());
        }

        movie.setTitle(dto.getTitle());
        movie.setDescription(dto.getDescription());
        movie.setDurationMinutes(dto.getDurationMinutes());
        movie.setGenre(dto.getGenre());
        movie.setReleaseDate(dto.getReleaseDate());
        movie.setStatus(dto.getStatus());
        movie.setTrailerUrl(dto.getTrailerUrl());

        // Handle File Upload - lưu vào static/images/posters/ để Spring Boot tự serve
        MultipartFile file = dto.getPosterFile();
        if (file != null && !file.isEmpty()) {
            String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
            String uniqueFileName = UUID.randomUUID().toString() + "_" + originalFileName;

            try {
                // Lấy thư mục lưu ảnh (tương đối từ thư mục gốc project)
                Path uploadDir = Paths.get(POSTER_DIR).toAbsolutePath().normalize();
                if (!Files.exists(uploadDir)) {
                    Files.createDirectories(uploadDir);
                }

                Path filePath = uploadDir.resolve(uniqueFileName);
                try (InputStream inputStream = file.getInputStream()) {
                    Files.copy(inputStream, filePath, StandardCopyOption.REPLACE_EXISTING);
                    movie.setPosterUrl(POSTER_URL_PREFIX + uniqueFileName);
                }

                // Also copy to target classes directory for immediate hot-serve in development mode
                try {
                    String targetDirStr = "target/classes/static/images/posters";
                    Path targetDir = Paths.get(targetDirStr).toAbsolutePath().normalize();
                    if (Files.exists(targetDir.getParent())) {
                        if (!Files.exists(targetDir)) {
                            Files.createDirectories(targetDir);
                        }
                        Path targetFilePath = targetDir.resolve(uniqueFileName);
                        Files.copy(filePath, targetFilePath, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (Exception ex) {
                    System.err.println("Could not copy to target classes directory: " + ex.getMessage());
                }
            } catch (IOException e) {
                throw new RuntimeException("Could not save poster image: " + originalFileName, e);
            }
        } else if (dto.getExistingPosterUrl() != null) {
            // Giữ nguyên ảnh cũ nếu không upload ảnh mới
            movie.setPosterUrl(dto.getExistingPosterUrl());
        }

        movieRepository.save(movie);
    }

    @Override
    @Transactional
    public void deleteMovie(Long id) {
        movieRepository.deleteById(id);
    }
}

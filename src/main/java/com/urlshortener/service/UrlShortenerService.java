package com.urlshortener.service;

import com.urlshortener.dto.UrlRequest;
import com.urlshortener.dto.UrlResponse;
import com.urlshortener.exception.DuplicateCodeException;
import com.urlshortener.exception.UrlExpiredException;
import com.urlshortener.exception.UrlNotFoundException;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.UrlMappingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class UrlShortenerService {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int CODE_LENGTH = 7;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UrlMappingRepository repository;

    @Value("${app.base-url}")
    private String baseUrl;

    public UrlShortenerService(UrlMappingRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public UrlResponse createShortUrl(UrlRequest request) {
        String code;

        if (request.getCustomCode() != null && !request.getCustomCode().isBlank()) {
            code = request.getCustomCode().trim();
            if (repository.existsByShortCode(code)) {
                throw new DuplicateCodeException("Custom code '" + code + "' is already taken. Please choose another.");
            }
        } else {
            code = generateUniqueCode();
        }

        LocalDateTime expiry = null;
        if (request.getExpiryDays() != null && request.getExpiryDays() > 0) {
            expiry = LocalDateTime.now().plusDays(request.getExpiryDays());
        }

        UrlMapping mapping = UrlMapping.builder()
                .originalUrl(request.getOriginalUrl())
                .shortCode(code)
                .expiryDate(expiry)
                .clickCount(0L)
                .build();

        UrlMapping saved = repository.save(mapping);
        return toResponse(saved);
    }

    public List<UrlResponse> getAllUrls() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public UrlResponse getUrlDetails(String shortCode) {
        return toResponse(findByCodeOrThrow(shortCode));
    }

    /**
     * Resolves a short code to its original URL and increments the click counter.
     * Throws if the code doesn't exist or the link has expired.
     */
    @Transactional
    public String resolveAndRegisterClick(String shortCode) {
        UrlMapping mapping = findByCodeOrThrow(shortCode);

        if (mapping.getExpiryDate() != null && mapping.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new UrlExpiredException("This short link has expired.");
        }

        mapping.setClickCount(mapping.getClickCount() + 1);
        repository.save(mapping);
        return mapping.getOriginalUrl();
    }

    @Transactional
    public void deleteUrl(String shortCode) {
        repository.delete(findByCodeOrThrow(shortCode));
    }

    public UrlMapping findByCodeOrThrow(String shortCode) {
        return repository.findByShortCode(shortCode)
                .orElseThrow(() -> new UrlNotFoundException("No URL found for short code: " + shortCode));
    }

    private String generateUniqueCode() {
        String code;
        do {
            code = randomCode();
        } while (repository.existsByShortCode(code));
        return code;
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private UrlResponse toResponse(UrlMapping mapping) {
        return UrlResponse.builder()
                .id(mapping.getId())
                .originalUrl(mapping.getOriginalUrl())
                .shortCode(mapping.getShortCode())
                .shortUrl(baseUrl + "/" + mapping.getShortCode())
                .qrCodeUrl(baseUrl + "/api/urls/" + mapping.getShortCode() + "/qrcode")
                .createdAt(mapping.getCreatedAt())
                .expiryDate(mapping.getExpiryDate())
                .clickCount(mapping.getClickCount())
                .build();
    }
}

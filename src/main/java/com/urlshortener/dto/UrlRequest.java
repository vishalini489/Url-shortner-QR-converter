package com.urlshortener.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UrlRequest {

    @NotBlank(message = "Original URL must not be blank")
    @Pattern(
            regexp = "^(https?://)[\\w.-]+(\\.[\\w.-]+)+[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=.%]*$",
            message = "Original URL must be a valid http or https URL"
    )
    private String originalUrl;

    /**
     * Optional vanity/custom short code. If left blank, a random one is generated.
     */
    @Pattern(regexp = "^$|^[a-zA-Z0-9_-]{4,20}$",
            message = "Custom code must be 4-20 characters: letters, numbers, underscore or hyphen only")
    private String customCode;

    /**
     * Optional number of days until the link expires. Null/0 means it never expires.
     */
    private Integer expiryDays;
}

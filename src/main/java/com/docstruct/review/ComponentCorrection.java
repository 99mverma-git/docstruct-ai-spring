package com.docstruct.review;

import com.docstruct.common.ComponentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** A reviewer's correction of a component's type, text and tags. */
public record ComponentCorrection(
        @NotNull ComponentType type,
        @NotBlank String content,
        @NotNull @Size(max = 10) List<@NotBlank String> tags) {
}

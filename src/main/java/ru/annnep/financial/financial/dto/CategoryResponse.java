package ru.annnep.financial.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.UserCategoryOverride;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class CategoryResponse {
    private Long id;
    private String name;
    private CategoryType type;
    private String color;
    private boolean system;
    private LocalDateTime createdAt;

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getType(), c.getColor(), c.isSystem(), c.getCreatedAt());
    }

    public static CategoryResponse from(Category c, UserCategoryOverride override) {
        if (override == null) {
            return from(c);
        }
        String name  = override.getName()  != null ? override.getName()  : c.getName();
        String color = override.getColor() != null ? override.getColor() : c.getColor();
        return new CategoryResponse(c.getId(), name, c.getType(), color, c.isSystem(), c.getCreatedAt());
    }
}

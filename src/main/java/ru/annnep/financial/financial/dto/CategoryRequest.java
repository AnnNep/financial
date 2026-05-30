package ru.annnep.financial.financial.dto;

import lombok.Data;
import ru.annnep.financial.financial.entity.CategoryType;

@Data
public class CategoryRequest {
    private String name;
    /** Тип категории: EXPENSE или INCOME. Обязателен при создании, игнорируется при обновлении. */
    private CategoryType type;
    /** Цвет категории в формате #RRGGBB. Если не указан, используется цвет по умолчанию. */
    private String color;
}

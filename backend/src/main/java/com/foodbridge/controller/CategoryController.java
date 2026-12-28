package com.foodbridge.controller;

import com.foodbridge.dto.CategoryResponse;
import com.foodbridge.repository.FoodCategoryRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only list of the food categories. Any logged-in user may read it. */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final FoodCategoryRepository categories;

    public CategoryController(FoodCategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    public List<CategoryResponse> list() {
        return categories.findAll(Sort.by("name")).stream()
                .map(c -> new CategoryResponse(c.getId(), c.getName(), c.getDescription()))
                .toList();
    }
}

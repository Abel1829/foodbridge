package com.foodbridge.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "food_categories")
public class FoodCategory{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80, unique = true)
    private String name;

    @Column(length = 255)
    private String description;

    protected FoodCategory(){
        // required by JPA
    }

    public Long getId(){
        return id;
    }
    public String getName(){
        return name;
    }
    public String getDescription(){
        return description;
    }
}

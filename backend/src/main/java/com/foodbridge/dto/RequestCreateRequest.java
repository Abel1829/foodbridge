package com.foodbridge.dto;

import jakarta.validation.constraints.Size;

public record RequestCreateRequest(@Size(max = 1000) String message){
}

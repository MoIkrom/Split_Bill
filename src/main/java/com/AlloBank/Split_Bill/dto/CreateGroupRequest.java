package com.AlloBank.Split_Bill.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateGroupRequest(@NotBlank String name,
                                 @NotNull @Size(min = 2, message = "a group needs at least 2 participants") List<@NotBlank String> participants) {
}

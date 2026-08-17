package com.sentinal.instance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class Request
{
    @NotBlank(message = "AWS account ID is required")
    @Pattern(regexp = "\\d{12}", message = "AWS account ID must contain exactly 12 digits")
    private String awsAccountId;

    @NotBlank(message = "EC2 instance ID is required")
    @Pattern(regexp = "i-[0-9a-fA-F]{8,17}", message = "EC2 instance ID is invalid")
    private String instanceId;

    @NotBlank(message = "AWS region is required")
    @Pattern(regexp = "[a-z]{2}(?:-gov)?-[a-z]+-\\d", message = "AWS region is invalid")
    private String region;

    @NotBlank(message = "Instance name is required")
    @Size(max = 80, message = "Instance name must be at most 80 characters")
    private String name;
}

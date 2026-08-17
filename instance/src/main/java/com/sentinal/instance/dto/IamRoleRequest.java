package com.sentinal.instance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class IamRoleRequest
{
    @NotBlank(message = "IAM role ARN is required")
    @Pattern(regexp = "arn:(aws|aws-us-gov|aws-cn):iam::\\d{12}:role/.+", message = "IAM role ARN is invalid")
    private String roleArn;

    @Size(max = 256, message = "External ID must be at most 256 characters")
    private String externalId;
}

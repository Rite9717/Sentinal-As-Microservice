package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;

public interface RemediationRunbookExecutor {

    String execute(RemediationTaskResponse task, InstanceRemediationContextDto context);
}

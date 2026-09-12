package com.sentinal.remediation.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RemediationVerificationSchedulerDisabledTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void doesNotRegisterSchedulerWhenDisabled() {
        assertThat(applicationContext.getBeansOfType(RemediationVerificationScheduler.class)).isEmpty();
    }
}

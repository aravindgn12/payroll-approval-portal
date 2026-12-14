package com.payrollbackend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:payroll;MODE=PostgreSQL",
        "spring.jpa.hibernate.ddl-auto=create-drop", "demo.seed=true"})
@AutoConfigureMockMvc
class WorkflowTest {
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        for (String name : new String[]{"OPERATOR_PASSWORD", "APPROVER_PASSWORD", "APPROVER2_PASSWORD",
                "APPROVER3_PASSWORD", "DB_PASSWORD"}) {
            String value = UUID.randomUUID().toString();
            registry.add(name, () -> value);
        }
        registry.add("JWT_SECRET", () -> java.util.Base64.getEncoder().encodeToString(
                UUID.randomUUID().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test void malformedTokenIsRejected() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test @WithMockUser(roles="OPERATOR")
    void operatorCannotApprove() throws Exception {
        mvc.perform(post("/api/us5/approval/approve")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(roles="APPROVER")
    void approverCanReadButCannotCreateOrOverride() throws Exception {
        mvc.perform(get("/api/us5/approval/pending")).andExpect(status().isOk());
        mvc.perform(post("/api/us3/batch")).andExpect(status().isForbidden());
        mvc.perform(put("/api/us5/approval/status/ref")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(username="operator", roles="OPERATOR")
    void serverDerivesApprovalCountAndIdentity() throws Exception {
        mvc.perform(post("/api/us3/batch").contentType("application/json").content("""
            {"batchReference":"example","debitAccount":{"id":1},"currency":"INR",
             "payments":[{"employeeId":"E1","employeeName":"Example","salaryAmount":2500000,
                          "currency":"INR","employeeAccountNo":"DEMO-1"}]}
            """)).andExpect(status().isOk()).andExpect(jsonPath("$.requiredApprovers").value(3))
                .andExpect(jsonPath("$.createdBy").value("operator"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
}

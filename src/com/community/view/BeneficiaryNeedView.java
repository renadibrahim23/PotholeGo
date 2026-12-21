package com.community.view;

import java.time.LocalDate;

import com.community.model.beneficiary.BeneficiaryNeed;

public record BeneficiaryNeedView(
        int id,
        int beneficiaryId,
        String beneficiaryName,
        String category,
        String description,
        BeneficiaryNeed.Priority priority,
        LocalDate identifiedAt,
        boolean offeredByMe) {
}

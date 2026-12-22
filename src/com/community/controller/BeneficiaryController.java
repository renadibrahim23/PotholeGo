package com.community.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.community.model.beneficiary.Beneficiary;
import com.community.model.beneficiary.BeneficiaryNeed;
import com.community.model.beneficiary.BeneficiaryType;
import com.community.model.beneficiary.CommunityProgram;
import com.community.model.beneficiary.Distribution;
import com.community.model.beneficiary.ImpactAssessment;
import com.community.model.beneficiary.NeedOffer;
import com.community.model.beneficiary.ProgramEnrollment;
import com.community.model.beneficiary.ResourceService;
import com.community.model.lookup.Role;
import com.community.model.user.User;
import com.community.repository.BeneficiaryRepository;
import com.community.repository.CampaignRepository;
import com.community.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/admin/beneficiaries")
public class BeneficiaryController {
    private final BeneficiaryRepository beneficiaries;
    private final CampaignRepository campaigns;
    private final UserRepository users;

    public BeneficiaryController(BeneficiaryRepository beneficiaries, CampaignRepository campaigns,
            UserRepository users) {
        this.beneficiaries = beneficiaries;
        this.campaigns = campaigns;
        this.users = users;
    }

    public record ManagementData(
            List<Beneficiary> beneficiaries,
            List<BeneficiaryNeed> needs,
            List<CommunityProgram> programs,
            List<ProgramEnrollment> enrollments,
            List<ResourceService> resourcesServices,
            List<Distribution> distributions,
            List<ImpactAssessment> impactAssessments,
            List<NeedOffer> needOffers) {
    }

    public record BeneficiaryRequest(
            String name, BeneficiaryType type, Integer residentUserId, Integer districtId, String serviceArea) {
    }

    public record ActiveRequest(Boolean active) {
    }

    public record NeedRequest(String category, String description, BeneficiaryNeed.Priority priority, Integer reportId) {
    }

    public record NeedStatusRequest(BeneficiaryNeed.Status status) {
    }

    public record ProgramRequest(
            String name, String description, Integer campaignId, LocalDate startsOn, LocalDate endsOn) {
    }

    public record EnrollmentRequest(int beneficiaryId) {
    }

    public record EnrollmentStatusRequest(ProgramEnrollment.Status status) {
    }

    public record ResourceServiceRequest(String name, String description, ResourceService.Type type, String unit) {
    }

    public record DistributionRequest(Integer resourceServiceId, Double quantity, LocalDate deliveredAt, String notes) {
    }

    public record ImpactAssessmentRequest(
            String metricName, Double baselineValue, Double followUpValue, String unit,
            LocalDate assessedAt, String notes) {
    }

    @GetMapping
    public ManagementData getManagementData(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return new ManagementData(
                beneficiaries.findBeneficiaries(),
                beneficiaries.findNeeds(),
                beneficiaries.findPrograms(),
                beneficiaries.findEnrollments(),
                beneficiaries.findResourcesServices(),
                beneficiaries.findDistributions(),
                beneficiaries.findImpactAssessments(),
                beneficiaries.findNeedOffers());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Beneficiary createBeneficiary(@RequestBody BeneficiaryRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        requireText(req.name(), "Name", 200);
        requireText(req.serviceArea(), "Service area", 200);
        if (req.districtId() != null && req.districtId() <= 0) {
            throw badRequest("District id must be greater than 0");
        }
        if (req.residentUserId() != null) {
            User resident = findUser(req.residentUserId());
            if (resident.getRole() == null || !Role.RESIDENT.equalsIgnoreCase(resident.getRole().getName())) {
                throw badRequest("Linked user must have the Resident role");
            }
        }

        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setName(req.name().trim());
        beneficiary.setType(req.type() == null ? BeneficiaryType.COMMUNITY : req.type());
        beneficiary.setResidentUserId(req.residentUserId());
        beneficiary.setDistrictId(req.districtId());
        beneficiary.setServiceArea(req.serviceArea().trim());
        return beneficiaries.createBeneficiary(beneficiary);
    }

    @PutMapping("/{id}/active")
    public Beneficiary updateBeneficiaryActive(@PathVariable int id, @RequestBody ActiveRequest req,
            HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (req.active() == null) {
            throw badRequest("Active status is required");
        }
        if (!beneficiaries.updateBeneficiaryActive(id, req.active())) {
            throw notFound("Beneficiary", id);
        }
        return findBeneficiary(id);
    }

    @PostMapping("/{id}/needs")
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiaryNeed createNeed(@PathVariable int id, @RequestBody NeedRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        findBeneficiary(id);
        requireText(req.category(), "Need category", 100);
        requireText(req.description(), "Need description", 4000);
        if (req.reportId() != null && req.reportId() <= 0) {
            throw badRequest("Report id must be greater than 0");
        }

        BeneficiaryNeed need = new BeneficiaryNeed();
        need.setBeneficiaryId(id);
        need.setReportId(req.reportId());
        need.setCategory(req.category().trim());
        need.setDescription(req.description().trim());
        if (req.priority() != null) {
            need.setPriority(req.priority());
        }
        return beneficiaries.createNeed(need);
    }

    @PutMapping("/needs/{id}")
    public BeneficiaryNeed updateNeedStatus(@PathVariable int id, @RequestBody NeedStatusRequest req,
            HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (req.status() == null) {
            throw badRequest("Need status is required");
        }
        return beneficiaries.updateNeedStatus(id, req.status())
                .orElseThrow(() -> notFound("Beneficiary need", id));
    }

    @PostMapping("/programs")
    @ResponseStatus(HttpStatus.CREATED)
    public CommunityProgram createProgram(@RequestBody ProgramRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        requireText(req.name(), "Program name", 200);
        requireText(req.description(), "Program description", 4000);
        if (req.startsOn() != null && req.endsOn() != null && req.endsOn().isBefore(req.startsOn())) {
            throw badRequest("Program end date cannot be before its start date");
        }
        if (req.campaignId() != null) {
            campaigns.findById(req.campaignId())
                    .orElseThrow(() -> notFound("Campaign", req.campaignId()));
        }

        CommunityProgram program = new CommunityProgram();
        program.setName(req.name().trim());
        program.setDescription(req.description().trim());
        program.setCampaignId(req.campaignId());
        program.setStartsOn(req.startsOn());
        program.setEndsOn(req.endsOn());
        return beneficiaries.createProgram(program);
    }

    @DeleteMapping("/programs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProgram(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (!beneficiaries.deleteProgramById(id)) {
            throw notFound("Program", id);
        }
    }

    @PostMapping("/programs/{id}/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public ProgramEnrollment enrollBeneficiary(@PathVariable int id, @RequestBody EnrollmentRequest req,
            HttpSession session) {
        AuthController.requireAdmin(session, users);
        findProgram(id);
        findBeneficiary(req.beneficiaryId());

        ProgramEnrollment enrollment = new ProgramEnrollment();
        enrollment.setProgramId(id);
        enrollment.setBeneficiaryId(req.beneficiaryId());
        return beneficiaries.createEnrollment(enrollment)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Beneficiary is already enrolled in this program"));
    }

    @PutMapping("/enrollments/{id}/status")
    public ProgramEnrollment updateEnrollmentStatus(@PathVariable int id, @RequestBody EnrollmentStatusRequest req,
            HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (req.status() == null) {
            throw badRequest("Enrollment status is required");
        }
        return beneficiaries.updateEnrollmentStatus(id, req.status())
                .orElseThrow(() -> notFound("Program enrollment", id));
    }

    @PostMapping("/resources-services")
    @ResponseStatus(HttpStatus.CREATED)
    public ResourceService createResourceService(@RequestBody ResourceServiceRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        requireText(req.name(), "Resource or service name", 200);
        requireText(req.description(), "Description", 4000);
        requireText(req.unit(), "Unit", 40);
        if (req.type() == null) {
            throw badRequest("Type must be RESOURCE or SERVICE");
        }
        String name = req.name().trim();
        if (beneficiaries.findResourceServiceByName(name).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A resource or service with that name already exists");
        }

        ResourceService resourceService = new ResourceService();
        resourceService.setName(name);
        resourceService.setDescription(req.description().trim());
        resourceService.setType(req.type());
        resourceService.setUnit(req.unit().trim());
        return beneficiaries.createResourceService(resourceService);
    }

    @PostMapping("/enrollments/{id}/distributions")
    @ResponseStatus(HttpStatus.CREATED)
    public Distribution createDistribution(@PathVariable int id, @RequestBody DistributionRequest req,
            HttpSession session) {
        User admin = AuthController.requireAdmin(session, users);
        findEnrollment(id);
        if (req.resourceServiceId() == null) {
            throw badRequest("A resource or service is required");
        }
        findResourceService(req.resourceServiceId());
        if (req.quantity() == null || !Double.isFinite(req.quantity()) || req.quantity() <= 0) {
            throw badRequest("Quantity must be a finite number greater than 0");
        }
        requireOptionalText(req.notes(), "Notes", 4000);

        Distribution distribution = new Distribution();
        distribution.setEnrollmentId(id);
        distribution.setResourceServiceId(req.resourceServiceId());
        distribution.setQuantity(req.quantity());
        if (req.deliveredAt() != null) {
            distribution.setDeliveredAt(req.deliveredAt());
        }
        distribution.setDeliveredByUserId(admin.getId());
        distribution.setNotes(trimToNull(req.notes()));
        return beneficiaries.createDistribution(distribution);
    }

    @PostMapping("/enrollments/{id}/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    public ImpactAssessment createImpactAssessment(@PathVariable int id, @RequestBody ImpactAssessmentRequest req,
            HttpSession session) {
        User admin = AuthController.requireAdmin(session, users);
        findEnrollment(id);
        requireText(req.metricName(), "Metric name", 120);
        requireText(req.unit(), "Unit", 40);
        requireOptionalText(req.notes(), "Notes", 4000);
        if (req.baselineValue() == null && req.followUpValue() == null) {
            throw badRequest("Enter a baseline value, a follow-up value, or both");
        }
        if (!isFinite(req.baselineValue()) || !isFinite(req.followUpValue())) {
            throw badRequest("Assessment values must be finite numbers");
        }

        ImpactAssessment assessment = new ImpactAssessment();
        assessment.setEnrollmentId(id);
        assessment.setMetricName(req.metricName().trim());
        assessment.setBaselineValue(req.baselineValue());
        assessment.setFollowUpValue(req.followUpValue());
        assessment.setUnit(req.unit().trim());
        if (req.assessedAt() != null) {
            assessment.setAssessedAt(req.assessedAt());
        }
        assessment.setAssessedByUserId(admin.getId());
        assessment.setNotes(trimToNull(req.notes()));
        return beneficiaries.createImpactAssessment(assessment);
    }

    private User findUser(int id) {
        return users.findById(id).orElseThrow(() -> notFound("User", id));
    }

    private Beneficiary findBeneficiary(int id) {
        return beneficiaries.findBeneficiaryById(id).orElseThrow(() -> notFound("Beneficiary", id));
    }

    private CommunityProgram findProgram(int id) {
        return beneficiaries.findProgramById(id).orElseThrow(() -> notFound("Program", id));
    }

    private ProgramEnrollment findEnrollment(int id) {
        return beneficiaries.findEnrollmentById(id).orElseThrow(() -> notFound("Program enrollment", id));
    }

    private ResourceService findResourceService(int id) {
        return beneficiaries.findResourceServiceById(id)
                .orElseThrow(() -> notFound("Resource or service", id));
    }

    private static void requireText(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            throw badRequest(label + " is required");
        }
        if (value.trim().length() > maxLength) {
            throw badRequest(label + " must be no more than " + maxLength + " characters");
        }
    }

    private static void requireOptionalText(String value, String label, int maxLength) {
        if (value != null && value.trim().length() > maxLength) {
            throw badRequest(label + " must be no more than " + maxLength + " characters");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isFinite(Double value) {
        return value == null || Double.isFinite(value);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String type, int id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }
}

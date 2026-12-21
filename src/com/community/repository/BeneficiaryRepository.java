package com.community.repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.beneficiary.Beneficiary;
import com.community.model.beneficiary.BeneficiaryNeed;
import com.community.model.beneficiary.BeneficiaryType;
import com.community.model.beneficiary.CommunityProgram;
import com.community.model.beneficiary.Distribution;
import com.community.model.beneficiary.ImpactAssessment;
import com.community.model.beneficiary.NeedOffer;
import com.community.model.beneficiary.ProgramEnrollment;
import com.community.model.beneficiary.ResourceService;
import com.community.view.BeneficiaryNeedView;

@Repository
public class BeneficiaryRepository {
    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public List<Beneficiary> findBeneficiaries() {
        return queryList("SELECT * FROM beneficiaries ORDER BY id", BeneficiaryRepository::toBeneficiary);
    }

    public Optional<Beneficiary> findBeneficiaryById(int id) {
        return queryOne("SELECT * FROM beneficiaries WHERE id = ?", BeneficiaryRepository::toBeneficiary, id);
    }

    public Beneficiary createBeneficiary(Beneficiary beneficiary) {
        beneficiary.setId(insertId(
                "INSERT INTO beneficiaries "
                        + "(name, beneficiary_type, resident_user_id, district_id, service_area, active, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                beneficiary.getName(), beneficiary.getType().name(), beneficiary.getResidentUserId(),
                beneficiary.getDistrictId(), beneficiary.getServiceArea(), beneficiary.isActive(),
                sqlDate(beneficiary.getCreatedAt())));
        return beneficiary;
    }

    public boolean updateBeneficiaryActive(int id, boolean active) {
        return execute("UPDATE beneficiaries SET active = ? WHERE id = ?", active, id) > 0;
    }

    public List<BeneficiaryNeed> findNeeds() {
        return queryList("SELECT * FROM beneficiary_needs ORDER BY identified_at DESC, id DESC",
                BeneficiaryRepository::toNeed);
    }

    public Optional<BeneficiaryNeed> findNeedById(int id) {
        return queryOne("SELECT * FROM beneficiary_needs WHERE id = ?", BeneficiaryRepository::toNeed, id);
    }

    public List<BeneficiaryNeedView> findOpenNeedsForPublic(Integer userId) {
        return queryList(
                "SELECT n.id, n.beneficiary_id, b.name AS beneficiary_name, n.category, n.description, "
                        + "n.priority, n.identified_at, EXISTS (SELECT 1 FROM beneficiary_need_offers o "
                        + "WHERE o.need_id = n.id AND o.user_id = ?) AS offered_by_me "
                        + "FROM beneficiary_needs n JOIN beneficiaries b ON b.id = n.beneficiary_id "
                        + "WHERE n.status = 'OPEN' AND b.active = TRUE "
                        + "ORDER BY n.identified_at DESC, n.priority DESC, n.id DESC",
                rs -> new BeneficiaryNeedView(
                        rs.getInt("id"),
                        rs.getInt("beneficiary_id"),
                        rs.getString("beneficiary_name"),
                        rs.getString("category"),
                        rs.getString("description"),
                        BeneficiaryNeed.Priority.valueOf(rs.getString("priority")),
                        localDate(rs.getDate("identified_at")),
                        rs.getBoolean("offered_by_me")),
                userId);
    }

    public boolean isNeedOpen(int id) {
        return queryOne(
                "SELECT 1 FROM beneficiary_needs n "
                        + "JOIN beneficiaries b ON b.id = n.beneficiary_id "
                        + "WHERE n.id = ? AND n.status = 'OPEN' AND b.active = TRUE",
                rs -> rs.getInt(1),
                id).isPresent();
    }

    public boolean createNeedOffer(int needId, int userId) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "INSERT INTO beneficiary_need_offers (need_id, user_id) "
                            + "SELECT n.id, ? FROM beneficiary_needs n "
                            + "JOIN beneficiaries b ON b.id = n.beneficiary_id "
                            + "WHERE n.id = ? AND n.status = 'OPEN' AND b.active = TRUE "
                            + "ON CONFLICT (need_id, user_id) DO NOTHING RETURNING id",
                    userId, needId)) {
                return rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not save beneficiary need offer", e);
            }
        }
    }

    public List<NeedOffer> findNeedOffers() {
        return queryList(
                "SELECT o.id, o.need_id, o.user_id, u.name AS user_name, u.email AS user_email, o.offered_at "
                        + "FROM beneficiary_need_offers o JOIN users u ON u.id = o.user_id "
                        + "ORDER BY o.offered_at, o.id",
                BeneficiaryRepository::toNeedOffer);
    }

    public BeneficiaryNeed createNeed(BeneficiaryNeed need) {
        need.setId(insertId(
                "INSERT INTO beneficiary_needs "
                        + "(beneficiary_id, report_id, category, description, priority, status, identified_at, resolved_at) "
                        + "VALUES (?, ?, ?, ?, ?, 'OPEN', ?, NULL) RETURNING id",
                need.getBeneficiaryId(), need.getReportId(), need.getCategory(), need.getDescription(),
                need.getPriority().name(), sqlDate(need.getIdentifiedAt())));
        need.setStatus(BeneficiaryNeed.Status.OPEN);
        need.setResolvedAt(null);
        return need;
    }

    public Optional<BeneficiaryNeed> updateNeedStatus(int id, BeneficiaryNeed.Status status) {
        return queryOne(
                "UPDATE beneficiary_needs SET status = ?, "
                        + "resolved_at = CASE WHEN ? = 'MET' "
                        + "THEN COALESCE(resolved_at, CURRENT_DATE) ELSE NULL END "
                        + "WHERE id = ? RETURNING *",
                BeneficiaryRepository::toNeed, status.name(), status.name(), id);
    }

    public List<CommunityProgram> findPrograms() {
        return queryList("SELECT * FROM community_programs ORDER BY id DESC", BeneficiaryRepository::toProgram);
    }

    public Optional<CommunityProgram> findProgramById(int id) {
        return queryOne("SELECT * FROM community_programs WHERE id = ?", BeneficiaryRepository::toProgram, id);
    }

    public CommunityProgram createProgram(CommunityProgram program) {
        program.setId(insertId(
                "INSERT INTO community_programs (name, description, campaign_id, starts_on, ends_on) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id",
                program.getName(), program.getDescription(), program.getCampaignId(),
                sqlDate(program.getStartsOn()), sqlDate(program.getEndsOn())));
        return program;
    }

    public boolean deleteProgramById(int id) {
        return execute("DELETE FROM community_programs WHERE id = ?", id) > 0;
    }

    public List<ProgramEnrollment> findEnrollments() {
        return queryList("SELECT * FROM program_enrollments ORDER BY enrolled_at DESC, id DESC",
                BeneficiaryRepository::toEnrollment);
    }

    public Optional<ProgramEnrollment> findEnrollmentById(int id) {
        return queryOne("SELECT * FROM program_enrollments WHERE id = ?", BeneficiaryRepository::toEnrollment, id);
    }

    public Optional<ProgramEnrollment> createEnrollment(ProgramEnrollment enrollment) {
        Optional<Integer> id = queryOne(
                "INSERT INTO program_enrollments (program_id, beneficiary_id, status, enrolled_at, completed_at) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT (program_id, beneficiary_id) DO NOTHING RETURNING id",
                result -> result.getInt("id"),
                enrollment.getProgramId(), enrollment.getBeneficiaryId(), enrollment.getStatus().name(),
                sqlDate(enrollment.getEnrolledAt()), sqlDate(enrollment.getCompletedAt()));
        if (id.isEmpty()) {
            return Optional.empty();
        }
        enrollment.setId(id.get());
        return Optional.of(enrollment);
    }

    public Optional<ProgramEnrollment> updateEnrollmentStatus(int id, ProgramEnrollment.Status status) {
        return queryOne(
                "UPDATE program_enrollments SET status = ?, "
                        + "completed_at = CASE WHEN ? = 'COMPLETED' "
                        + "THEN COALESCE(completed_at, CURRENT_DATE) ELSE NULL END "
                        + "WHERE id = ? RETURNING *",
                BeneficiaryRepository::toEnrollment, status.name(), status.name(), id);
    }

    public List<ResourceService> findResourcesServices() {
        return queryList("SELECT * FROM resources_services ORDER BY name", BeneficiaryRepository::toResourceService);
    }

    public Optional<ResourceService> findResourceServiceById(int id) {
        return queryOne("SELECT * FROM resources_services WHERE id = ?", BeneficiaryRepository::toResourceService, id);
    }

    public Optional<ResourceService> findResourceServiceByName(String name) {
        return queryOne("SELECT * FROM resources_services WHERE name = ?", BeneficiaryRepository::toResourceService, name);
    }

    public ResourceService createResourceService(ResourceService resourceService) {
        resourceService.setId(insertId(
                "INSERT INTO resources_services (name, description, resource_type, unit, active) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id",
                resourceService.getName(), resourceService.getDescription(), resourceService.getType().name(),
                resourceService.getUnit(), resourceService.isActive()));
        return resourceService;
    }

    public List<Distribution> findDistributions() {
        return queryList("SELECT * FROM distributions ORDER BY delivered_at DESC, id DESC",
                BeneficiaryRepository::toDistribution);
    }

    public Distribution createDistribution(Distribution distribution) {
        distribution.setId(insertId(
                "INSERT INTO distributions "
                        + "(enrollment_id, resource_service_id, quantity, delivered_at, delivered_by_user_id, notes) "
                        + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id",
                distribution.getEnrollmentId(), distribution.getResourceServiceId(), distribution.getQuantity(),
                sqlDate(distribution.getDeliveredAt()), distribution.getDeliveredByUserId(), distribution.getNotes()));
        return distribution;
    }

    public List<ImpactAssessment> findImpactAssessments() {
        return queryList("SELECT * FROM impact_assessments ORDER BY assessed_at DESC, id DESC",
                BeneficiaryRepository::toImpactAssessment);
    }

    public ImpactAssessment createImpactAssessment(ImpactAssessment assessment) {
        assessment.setId(insertId(
                "INSERT INTO impact_assessments "
                        + "(enrollment_id, metric_name, baseline_value, follow_up_value, unit, assessed_at, "
                        + "assessed_by_user_id, notes) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                assessment.getEnrollmentId(), assessment.getMetricName(), assessment.getBaselineValue(),
                assessment.getFollowUpValue(), assessment.getUnit(), sqlDate(assessment.getAssessedAt()),
                assessment.getAssessedByUserId(), assessment.getNotes()));
        return assessment;
    }

    private <T> List<T> queryList(String sql, RowMapper<T> mapper, Object... params) {
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                List<T> values = new ArrayList<>();
                while (rs.next()) {
                    values.add(mapper.map(rs));
                }
                return values;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load beneficiary data", e);
            }
        }
    }

    private <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                return rs.next() ? Optional.of(mapper.map(rs)) : Optional.empty();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load beneficiary data", e);
            }
        }
    }

    private int insertId(String sql, Object... params) {
        return queryOne(sql, result -> result.getInt("id"), params)
                .orElseThrow(() -> new IllegalStateException("Insert did not return an id"));
    }

    private int execute(String sql, Object... params) {
        synchronized (db) {
            try {
                return db.execute(sql, params);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update beneficiary data", e);
            }
        }
    }

    private static Beneficiary toBeneficiary(ResultSet rs) throws SQLException {
        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setId(rs.getInt("id"));
        beneficiary.setName(rs.getString("name"));
        beneficiary.setType(BeneficiaryType.valueOf(rs.getString("beneficiary_type")));
        beneficiary.setResidentUserId(nullableInt(rs, "resident_user_id"));
        beneficiary.setDistrictId(nullableInt(rs, "district_id"));
        beneficiary.setServiceArea(rs.getString("service_area"));
        beneficiary.setActive(rs.getBoolean("active"));
        beneficiary.setCreatedAt(localDate(rs.getDate("created_at")));
        return beneficiary;
    }

    private static BeneficiaryNeed toNeed(ResultSet rs) throws SQLException {
        BeneficiaryNeed need = new BeneficiaryNeed();
        need.setId(rs.getInt("id"));
        need.setBeneficiaryId(rs.getInt("beneficiary_id"));
        need.setReportId(nullableInt(rs, "report_id"));
        need.setCategory(rs.getString("category"));
        need.setDescription(rs.getString("description"));
        need.setPriority(BeneficiaryNeed.Priority.valueOf(rs.getString("priority")));
        need.setStatus(BeneficiaryNeed.Status.valueOf(rs.getString("status")));
        need.setIdentifiedAt(localDate(rs.getDate("identified_at")));
        need.setResolvedAt(localDate(rs.getDate("resolved_at")));
        return need;
    }

    private static NeedOffer toNeedOffer(ResultSet rs) throws SQLException {
        NeedOffer offer = new NeedOffer();
        offer.setId(rs.getInt("id"));
        offer.setNeedId(rs.getInt("need_id"));
        offer.setUserId(rs.getInt("user_id"));
        offer.setUserName(rs.getString("user_name"));
        offer.setUserEmail(rs.getString("user_email"));
        offer.setOfferedAt(rs.getTimestamp("offered_at").toLocalDateTime());
        return offer;
    }

    private static CommunityProgram toProgram(ResultSet rs) throws SQLException {
        CommunityProgram program = new CommunityProgram();
        program.setId(rs.getInt("id"));
        program.setName(rs.getString("name"));
        program.setDescription(rs.getString("description"));
        program.setCampaignId(nullableInt(rs, "campaign_id"));
        program.setStatus(CommunityProgram.Status.ACTIVE);
        program.setStartsOn(localDate(rs.getDate("starts_on")));
        program.setEndsOn(localDate(rs.getDate("ends_on")));
        return program;
    }

    private static ProgramEnrollment toEnrollment(ResultSet rs) throws SQLException {
        ProgramEnrollment enrollment = new ProgramEnrollment();
        enrollment.setId(rs.getInt("id"));
        enrollment.setProgramId(rs.getInt("program_id"));
        enrollment.setBeneficiaryId(rs.getInt("beneficiary_id"));
        enrollment.setStatus(ProgramEnrollment.Status.valueOf(rs.getString("status")));
        enrollment.setEnrolledAt(localDate(rs.getDate("enrolled_at")));
        enrollment.setCompletedAt(localDate(rs.getDate("completed_at")));
        return enrollment;
    }

    private static ResourceService toResourceService(ResultSet rs) throws SQLException {
        ResourceService resourceService = new ResourceService();
        resourceService.setId(rs.getInt("id"));
        resourceService.setName(rs.getString("name"));
        resourceService.setDescription(rs.getString("description"));
        resourceService.setType(ResourceService.Type.valueOf(rs.getString("resource_type")));
        resourceService.setUnit(rs.getString("unit"));
        resourceService.setActive(rs.getBoolean("active"));
        return resourceService;
    }

    private static Distribution toDistribution(ResultSet rs) throws SQLException {
        Distribution distribution = new Distribution();
        distribution.setId(rs.getInt("id"));
        distribution.setEnrollmentId(rs.getInt("enrollment_id"));
        distribution.setResourceServiceId(rs.getInt("resource_service_id"));
        distribution.setQuantity(rs.getDouble("quantity"));
        distribution.setDeliveredAt(localDate(rs.getDate("delivered_at")));
        distribution.setDeliveredByUserId(rs.getInt("delivered_by_user_id"));
        distribution.setNotes(rs.getString("notes"));
        return distribution;
    }

    private static ImpactAssessment toImpactAssessment(ResultSet rs) throws SQLException {
        ImpactAssessment assessment = new ImpactAssessment();
        assessment.setId(rs.getInt("id"));
        assessment.setEnrollmentId(rs.getInt("enrollment_id"));
        assessment.setMetricName(rs.getString("metric_name"));
        assessment.setBaselineValue(nullableDouble(rs, "baseline_value"));
        assessment.setFollowUpValue(nullableDouble(rs, "follow_up_value"));
        assessment.setUnit(rs.getString("unit"));
        assessment.setAssessedAt(localDate(rs.getDate("assessed_at")));
        assessment.setAssessedByUserId(rs.getInt("assessed_by_user_id"));
        assessment.setNotes(rs.getString("notes"));
        return assessment;
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static Double nullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static LocalDate localDate(Date value) {
        return value == null ? null : value.toLocalDate();
    }

    private static Date sqlDate(LocalDate value) {
        return value == null ? null : Date.valueOf(value);
    }

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }
}

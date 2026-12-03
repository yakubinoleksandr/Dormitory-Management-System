package ua.kpi.dormitory.settlement;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.dormitory.account.AccountRepository;
import ua.kpi.dormitory.common.ApiException;
import ua.kpi.dormitory.inventory.DormitoryRepository;
import ua.kpi.dormitory.profile.ResidentProfile;
import ua.kpi.dormitory.profile.ResidentProfileRepository;
import ua.kpi.dormitory.security.AccessPolicy;
import ua.kpi.dormitory.security.AuthenticatedUser;

import java.time.LocalDateTime;
import java.util.List;

/** FR-06: мешканець подає власну заявку на поселення (акаунт береться з токена). */
@Service
public class SettlementApplicationService {
    private final SettlementApplicationRepository applications;
    private final AccountRepository accounts;
    private final DormitoryRepository dormitories;
    private final AccessPolicy access;
    private final ResidentProfileRepository profiles;
    private final SettlementRepository settlements;

    public SettlementApplicationService(SettlementApplicationRepository applications, AccountRepository accounts,
                                        DormitoryRepository dormitories, AccessPolicy access,
                                        ResidentProfileRepository profiles, SettlementRepository settlements) {
        this.access = access;
        this.profiles = profiles;
        this.settlements = settlements;
        this.applications = applications;
        this.accounts = accounts;
        this.dormitories = dormitories;
    }

    @Transactional
    public SettlementDtos.ApplicationResponse create(AuthenticatedUser user, SettlementDtos.CreateApplicationRequest req) {
        Long dormitoryId = req.dormitoryId();
        // D-12: мешканець, який уже проживає, переселяється завідуючою (FR-08), а не новою заявою
        if (settlements.existsByResidentAccountIdAndStatus(user.id(), SettlementStatus.ACTIVE)) {
            throw ApiException.conflict("У вас уже є чинний договір поселення; нова заява не потрібна");
        }
        if (applications.existsByResidentAccountIdAndDormitoryIdAndStatus(user.id(), dormitoryId, ApplicationStatus.PENDING)) {
            throw ApiException.conflict("Заявка до цього гуртожитку вже очікує розгляду");
        }
        SettlementApplication app = new SettlementApplication();
        app.setResidentAccount(accounts.getReferenceById(user.id()));
        app.setDormitory(dormitories.findById(dormitoryId)
                .orElseThrow(() -> ApiException.notFound("Гуртожиток не знайдено")));
        app.setStatus(ApplicationStatus.PENDING);
        app.setCreatedAt(LocalDateTime.now());
        app = applications.save(app);
        updateProfile(user.id(), req);
        return new SettlementDtos.ApplicationResponse(app.getId(), dormitoryId, app.getStatus());
    }

    /** Дані, які студент указав у заяві, зберігаються в його профілі (там їх бачить і редагує завідуюча). */
    private void updateProfile(Long accountId, SettlementDtos.CreateApplicationRequest req) {
        ResidentProfile profile = profiles.findByAccountId(accountId)
                .orElseThrow(() -> ApiException.notFound("Профіль мешканця не знайдено"));
        if (req.course() != null) {
            profile.setCourse(req.course());
        }
        if (req.groupName() != null && !req.groupName().isBlank()) {
            profile.setGroupName(req.groupName().trim());
        }
        if (req.phone() != null && !req.phone().isBlank()) {
            profile.setPhone(req.phone().trim());
        }
        if (req.benefitsInfo() != null && !req.benefitsInfo().isBlank()) {
            profile.setBenefitsInfo(req.benefitsInfo().trim());
        }
    }

    @Transactional(readOnly = true)
    public List<SettlementDtos.ApplicationResponse> mine(AuthenticatedUser user) {
        return applications.findByResidentAccountIdOrderByCreatedAtDesc(user.id()).stream()
                .map(a -> new SettlementDtos.ApplicationResponse(a.getId(), a.getDormitory().getId(), a.getStatus()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationRow> forDormitory(AuthenticatedUser manager, Long dormitoryId, ApplicationStatus status) {
        access.requireManagerOf(manager, dormitoryId);
        return applications.findRows(dormitoryId, status);
    }
}

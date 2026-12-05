package ua.kpi.dormitory.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ua.kpi.dormitory.common.ApiException;
import ua.kpi.dormitory.profile.DormitoryManagerRepository;
import ua.kpi.dormitory.settlement.SettlementRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** NFR-04: роль + приналежність гуртожитку. */
class AccessPolicyTest {
    private final DormitoryManagerRepository managers = mock(DormitoryManagerRepository.class);
    private final SettlementRepository settlements = mock(SettlementRepository.class);
    private final AccessPolicy policy = new AccessPolicy(managers, settlements);

    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(1L, "admin", "ROLE_ADMIN");
    private static final AuthenticatedUser MANAGER = new AuthenticatedUser(2L, "manager", "ROLE_MANAGER");
    private static final AuthenticatedUser RESIDENT = new AuthenticatedUser(3L, "student", "ROLE_RESIDENT");

    @Test
    void managerOfOwnDormitoryPasses() {
        when(managers.existsByAccountIdAndDormitoryId(2L, 10L)).thenReturn(true);
        assertDoesNotThrow(() -> policy.requireManagerOf(MANAGER, 10L));
    }

    @Test
    void managerOfAnotherDormitoryIsForbidden() {
        when(managers.existsByAccountIdAndDormitoryId(2L, 11L)).thenReturn(false);
        ApiException e = assertThrows(ApiException.class, () -> policy.requireManagerOf(MANAGER, 11L));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void adminAndResidentAreNotManagers() {
        assertThrows(ApiException.class, () -> policy.requireManagerOf(ADMIN, 10L));
        assertThrows(ApiException.class, () -> policy.requireManagerOf(RESIDENT, 10L));
    }

    @Test
    void adminViewsAnyDormitory() {
        assertDoesNotThrow(() -> policy.requireCanView(ADMIN, 99L));
    }

    @Test
    void residentViewsOnlyDormitoryWithActiveContract() {
        when(settlements.existsActiveInDormitory(3L, 10L)).thenReturn(true);
        when(settlements.existsActiveInDormitory(3L, 11L)).thenReturn(false);
        assertDoesNotThrow(() -> policy.requireCanView(RESIDENT, 10L));
        assertThrows(ApiException.class, () -> policy.requireCanView(RESIDENT, 11L));
    }
}

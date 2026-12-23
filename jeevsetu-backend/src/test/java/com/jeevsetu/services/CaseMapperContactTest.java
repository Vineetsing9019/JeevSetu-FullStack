package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.jeevsetu.dto.Dtos.ContactDto;
import com.jeevsetu.models.CaseStatus;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;

// "contact" in a CaseDto: only the reporter and the helper see each other's phone, only while the rescue is on
class CaseMapperContactTest {

    private final CaseMapper mapper = new CaseMapper();
    private User reporter;
    private User helper;
    private RescueCase sos;

    private static User user(Long id, String name, String phone, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setPhone(phone);
        u.setRole(role);
        return u;
    }

    @BeforeEach
    void setUp() {
        reporter = user(1L, "Priya Patil", "9000000003", Role.USER);
        helper = user(2L, "Amit Shah", "9000000002", Role.USER);
        sos = new RescueCase();
        sos.setReporter(reporter);
        sos.setHelper(helper);
        sos.setStatus(CaseStatus.GOING);
    }

    @Test
    @DisplayName("the reporter sees the helper's name and phone, the helper sees the reporter's")
    void reporterAndHelper() {
        assertThat(mapper.contact(sos, reporter)).isEqualTo(new ContactDto("helper", "Amit Shah", "9000000002"));
        assertThat(mapper.contact(sos, helper)).isEqualTo(new ContactDto("reporter", "Priya Patil", "9000000003"));
        sos.setStatus(CaseStatus.AT_VET);
        assertThat(mapper.contact(sos, reporter)).isNotNull();
    }

    @Test
    @DisplayName("strangers, guests and the admin get no contact")
    void othersGetNull() {
        assertThat(mapper.contact(sos, user(3L, "Rohit Jadhav", "9000000004", Role.USER))).isNull();
        assertThat(mapper.contact(sos, user(9L, "Vineet Girase", "9000000001", Role.ADMIN))).isNull();
        assertThat(mapper.contact(sos, null)).isNull();
    }

    @Test
    @DisplayName("no contact when nobody is helping, or after the SOS is safe or closed")
    void onlyWhileRescueIsOn() {
        sos.setStatus(CaseStatus.SAFE);
        assertThat(mapper.contact(sos, reporter)).isNull();
        sos.setStatus(CaseStatus.CLOSED);
        assertThat(mapper.contact(sos, helper)).isNull();
        sos.setStatus(CaseStatus.OPEN);
        sos.setHelper(null);
        assertThat(mapper.contact(sos, reporter)).isNull();
    }
}

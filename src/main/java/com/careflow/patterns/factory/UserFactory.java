package com.careflow.patterns.factory;

import com.careflow.enums.Role;
import com.careflow.model.AccountantUser;
import com.careflow.model.AdministratorUser;
import com.careflow.model.DoctorUser;
import com.careflow.model.PharmacistUser;
import com.careflow.model.ReceptionistUser;
import com.careflow.model.User;

/**
 * <b>Factory Method pattern</b> - creates the right {@link User} subclass for a {@link Role}.
 *
 * <p>Callers (the admin "Add user" form, demo data seeding and the JSON loader) only know the role
 * they need; the factory decides which concrete class carries that role's permissions. Because
 * the switch is exhaustive, adding a new role is a compile error here until it is handled.</p>
 */
public final class UserFactory {

    private UserFactory() {
    }

    /**
     * @param doctorId id of the linked doctor profile; only used for {@link Role#DOCTOR}
     */
    public static User create(Role role, String id, String username, String fullName, String doctorId) {
        return switch (role) {
            case ADMINISTRATOR -> new AdministratorUser(id, username, fullName);
            case RECEPTIONIST -> new ReceptionistUser(id, username, fullName);
            case DOCTOR -> new DoctorUser(id, username, fullName, doctorId);
            case PHARMACIST -> new PharmacistUser(id, username, fullName);
            case ACCOUNTANT -> new AccountantUser(id, username, fullName);
        };
    }
}

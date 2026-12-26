package com.rainwater.service;

import com.rainwater.dao.InstitutionDao;
import com.rainwater.model.Institution;
import com.rainwater.util.DatabaseInitializer;

import java.util.regex.Pattern;

/**
 * The institution profile. The application serves one institution per database, so there is
 * exactly one profile; it can be changed at any time (for example when another institution
 * starts using the software).
 */
public class InstitutionService {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern PHONE = Pattern.compile("[0-9+()\\-\\s]{5,30}");

    private final InstitutionDao institutions = new InstitutionDao();

    public Institution get() throws ServiceException {
        return Db.run(c -> {
            Institution i = institutions.find(c);
            return i != null ? i : new Institution(DatabaseInitializer.DEFAULT_INSTITUTION_NAME, "", "", "", "");
        });
    }

    /** True while the profile still has the placeholder name given to databases without one. */
    public boolean isPlaceholder() throws ServiceException {
        return DatabaseInitializer.DEFAULT_INSTITUTION_NAME.equals(get().name());
    }

    public void update(String name, String location, String contactPerson, String contactEmail,
                       String contactPhone) throws ServiceException {
        String cleanName = Validation.requireText(name, "Institution name", 120);
        String cleanLocation = Validation.optionalText(location, "Location / address", 200);
        String cleanPerson = Validation.optionalText(contactPerson, "Contact person or office", 100);
        String cleanEmail = Validation.optionalText(contactEmail, "Contact e-mail", 120);
        String cleanPhone = Validation.optionalText(contactPhone, "Contact phone", 30);
        if (!cleanEmail.isEmpty() && !EMAIL.matcher(cleanEmail).matches()) {
            throw new ServiceException("Contact e-mail is not a valid address, for example estate@college.edu.");
        }
        if (!cleanPhone.isEmpty() && !PHONE.matcher(cleanPhone).matches()) {
            throw new ServiceException("Contact phone may only contain digits, spaces, +, - and brackets.");
        }
        Institution profile = new Institution(cleanName, cleanLocation, cleanPerson, cleanEmail, cleanPhone);
        Db.run(c -> {
            institutions.save(c, profile);
            return null;
        });
    }
}

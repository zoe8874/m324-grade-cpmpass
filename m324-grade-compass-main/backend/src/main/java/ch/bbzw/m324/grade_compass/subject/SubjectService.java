package ch.bbzw.m324.grade_compass.subject;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Enthält die Geschäftslogik für Schulfächer.
 * <p>
 * Der Service legt Fächer an, liest, ändert und löscht sie. Er stellt sicher,
 * dass jeder Fachname nur einmal vorkommt, wobei Gross- und Kleinschreibung
 * nicht beachtet werden.
 */
@Service
public class SubjectService {

    private final SubjectRepository repository;

    /**
     * Erstellt einen neuen Service.
     *
     * @param repository Repository für den Datenbankzugriff auf Fächer
     */
    public SubjectService(SubjectRepository repository) {
        this.repository = repository;
    }

    /**
     * Legt ein neues Fach an.
     * <p>
     * Leerzeichen am Anfang und am Ende des Namens werden entfernt.
     *
     * @param request Anfrage mit dem Namen des neuen Fachs
     * @return das gespeicherte Fach inklusive der vergebenen ID
     * @throws ResponseStatusException mit Status 409 (Conflict), wenn bereits
     *                                 ein Fach mit diesem Namen existiert
     */
    public SubjectResponse create(CreateSubjectRequest request) {
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Subject already exists: " + name);
        }
        return SubjectResponse.from(repository.save(new Subject(name)));
    }

    /**
     * Liefert alle gespeicherten Fächer.
     *
     * @return Liste aller Fächer; leer, wenn noch keine Fächer existieren
     */
    public List<SubjectResponse> findAll() {
        return repository.findAll().stream().map(SubjectResponse::from).toList();
    }

    /**
     * Ändert den Namen eines bestehenden Fachs.
     * <p>
     * Leerzeichen am Anfang und am Ende des neuen Namens werden entfernt.
     *
     * @param id      ID des Fachs, das geändert werden soll
     * @param request Anfrage mit dem neuen Namen
     * @return das geänderte Fach
     * @throws ResponseStatusException mit Status 404 (Not Found), wenn kein
     *                                 Fach mit dieser ID existiert, oder mit
     *                                 Status 409 (Conflict), wenn ein anderes
     *                                 Fach bereits diesen Namen hat
     */
    @Transactional
    public SubjectResponse update(Long id, CreateSubjectRequest request) {
        Subject subject = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found: " + id));
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Subject already exists: " + name);
        }
        subject.setName(name);
        return SubjectResponse.from(repository.save(subject));
    }

    /**
     * Löscht ein Fach.
     *
     * @param id ID des Fachs, das gelöscht werden soll
     * @throws ResponseStatusException mit Status 404 (Not Found), wenn kein
     *                                 Fach mit dieser ID existiert
     */
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found: " + id);
        }
        repository.deleteById(id);
    }
}
package dao;

import exception.DuplicateRecordException;
import exception.InvalidDataException;
import exception.RecordNotFoundException;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Reusable generic data-access contract for EduTrack entities.
 *
 * <p>T is the entity type and ID is the primary-key type. StudentDAO implements
 * Repository&lt;Student, Integer&gt; and TeacherDAO implements
 * Repository&lt;Teacher, Integer&gt; so callers get compile-time type safety
 * (no casts) while the checked exception contract of the existing JDBC DAOs is
 * preserved.</p>
 *
 * @param <T>  entity type handled by the repository
 * @param <ID> primary key type of the entity
 */
public interface Repository<T, ID> {

    T create(T entity) throws SQLException, DuplicateRecordException;

    Optional<T> findById(ID id) throws SQLException, InvalidDataException;

    List<T> findAll() throws SQLException, InvalidDataException;

    boolean update(T entity) throws SQLException, RecordNotFoundException, DuplicateRecordException;

    boolean delete(ID id) throws SQLException, RecordNotFoundException;

    /**
     * Generic convenience method: true when a row exists for the given key.
     */
    default boolean existsById(ID id) throws SQLException, InvalidDataException {
        return findById(id).isPresent();
    }
}

package com.example.springbootproject.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserRequest;
import com.example.springbootproject.dto.UserResponse;
import com.example.springbootproject.entity.UserEntity;
import com.example.springbootproject.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.MappingException;
import org.modelmapper.ModelMapper;
import org.modelmapper.spi.ErrorMessage;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

/**
 * Unit tests for UserService, written in the BDD style (given / when / then)
 * provided by BDDMockito.
 *
 * No Spring context is started: the service is a plain object whose two
 * collaborators are mocked, so these tests run in milliseconds.
 *
 * ModelMapper is mocked rather than real because several cases below have to make
 * the mapping itself fail, which is impossible to trigger on a real mapper.
 *
 * One @Nested class per service method. Besides grouping the report, this gives
 * each method its own namespace: "save fails" and "the user does not exist" are
 * cases in more than one method, and without nesting every one of them would need
 * an artificial suffix to keep the Java method names unique.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private UserService userService;

    @Captor
    private ArgumentCaptor<Sort> sortCaptor;

    @Captor
    private ArgumentCaptor<UserEntity> entityCaptor;

    private static final long MISSING_ID = 999L;

    @Nested
    @DisplayName("findAll()")
    class FindAll {

        @Test
        @DisplayName("returns the mapped response list when active users exist")
        void should_returnMappedUserResponseList_whenActiveUsersExist() {
            // given
            UserEntity firstEntity = userEntity(1L, "Leanne Graham");
            UserEntity secondEntity = userEntity(2L, "Ervin Howell");
            UserResponse firstDto = userResponse(1L, "Leanne Graham");
            UserResponse secondDto = userResponse(2L, "Ervin Howell");

            given(userRepository.findAllByDeletedAtIsNull(any(Sort.class)))
                    .willReturn(List.of(firstEntity, secondEntity));
            given(modelMapper.map(firstEntity, UserResponse.class)).willReturn(firstDto);
            given(modelMapper.map(secondEntity, UserResponse.class)).willReturn(secondDto);

            // when
            List<UserResponse> result = userService.findAll();

            // then
            assertThat(result).containsExactly(firstDto, secondDto);

            // The sort order is part of the contract: without this check, changing it to
            // DESC or to another property would still leave the test green.
            then(userRepository).should().findAllByDeletedAtIsNull(sortCaptor.capture());
            assertThat(sortCaptor.getValue()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));

            then(modelMapper).should(times(2)).map(any(UserEntity.class), eq(UserResponse.class));
        }

        @Test
        @DisplayName("returns an empty list when every user is soft deleted")
        void should_returnEmptyList_whenNoActiveUserExists() {
            // given
            given(userRepository.findAllByDeletedAtIsNull(any(Sort.class))).willReturn(List.of());

            // when
            List<UserResponse> result = userService.findAll();

            // then — an empty collection is a valid result, not an error
            assertThat(result).isEmpty();

            // Proves the stream never ran the mapping lambda, rather than the result
            // merely happening to be empty.
            then(modelMapper).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when the query fails")
        void should_throwRuntimeException_whenRepositoryFails() {
            // given
            willThrow(new DataAccessResourceFailureException("database is down"))
                    .given(userRepository).findAllByDeletedAtIsNull(any(Sort.class));

            // when / then
            assertThatThrownBy(() -> userService.findAll())
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Cannot get all user")
                    .hasCauseInstanceOf(DataAccessResourceFailureException.class);

            // The query blew up, so nothing should have reached the mapper
            then(modelMapper).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping fails")
        void should_throwRuntimeException_whenMappingFails() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            given(userRepository.findAllByDeletedAtIsNull(any(Sort.class))).willReturn(List.of(entity));
            given(modelMapper.map(entity, UserResponse.class)).willThrow(mappingFailure());

            // when / then — same exception and message as the case above, so the cause is
            // the only thing that tells the two failures apart
            assertThatThrownBy(() -> userService.findAll())
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Cannot get all user")
                    .hasCauseInstanceOf(MappingException.class);

            // The query itself succeeded; the failure happened afterwards, while mapping
            then(userRepository).should().findAllByDeletedAtIsNull(any(Sort.class));
        }
    }

    @Nested
    @DisplayName("findUserById()")
    class FindUserById {

        @Test
        @DisplayName("returns the mapped response when the user exists")
        void should_returnUserResponse_whenUserExists() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            UserResponse expectedDto = userResponse(1L, "Leanne Graham");

            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(entity));
            given(modelMapper.map(entity, UserResponse.class)).willReturn(expectedDto);

            // when
            UserResponse result = userService.findUserById(1L);

            // then
            assertThat(result).isEqualTo(expectedDto);

            // Reading through the soft-delete aware query is the whole point: the plain
            // findById() inherited from JpaRepository would also return deleted rows.
            then(userRepository).should().findByIdAndDeletedAtIsNull(1L);
        }

        @Test
        @DisplayName("throws ResourceNotFoundException when the user does not exist")
        void should_throwResourceNotFoundException_whenUserDoesNotExist() {
            // given
            given(userRepository.findByIdAndDeletedAtIsNull(MISSING_ID)).willReturn(Optional.empty());

            // when / then — isExactlyInstanceOf, not isInstanceOf: the service catches
            // ResourceNotFoundException separately and rethrows it untouched, and that is
            // what lets the controller answer 404 instead of 500. Wrapping it in a plain
            // RuntimeException would still satisfy isInstanceOf while breaking the API.
            assertThatThrownBy(() -> userService.findUserById(MISSING_ID))
                    .isExactlyInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("User id " + MISSING_ID + " not found")
                    .hasNoCause();

            then(modelMapper).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when the query fails")
        void should_throwRuntimeException_whenRepositoryFails() {
            // given
            willThrow(new DataAccessResourceFailureException("database is down"))
                    .given(userRepository).findByIdAndDeletedAtIsNull(1L);

            // when / then
            assertThatThrownBy(() -> userService.findUserById(1L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Cannot get user by id")
                    .hasCauseInstanceOf(DataAccessResourceFailureException.class);

            then(modelMapper).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping fails")
        void should_throwRuntimeException_whenMappingFails() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(entity));
            given(modelMapper.map(entity, UserResponse.class)).willThrow(mappingFailure());

            // when / then
            assertThatThrownBy(() -> userService.findUserById(1L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Cannot get user by id")
                    .hasCauseInstanceOf(MappingException.class);
        }
    }

    @Nested
    @DisplayName("createUser()")
    class CreateUser {

        @Test
        @DisplayName("returns the response built from the saved entity when the request is valid")
        void should_returnCreatedUserResponse_whenRequestIsValid() {
            // given
            UserRequest request = userRequest("Leanne Graham");
            UserEntity entity = userEntity(null, "Leanne Graham");
            UserEntity savedEntity = userEntity(11L, "Leanne Graham");
            UserResponse expectedDto = userResponse(11L, "Leanne Graham");

            // Both directions are stubbed with explicit arguments, never any(), so a
            // failure in one direction can never be mistaken for the other.
            given(modelMapper.map(request, UserEntity.class)).willReturn(entity);
            given(userRepository.save(entity)).willReturn(savedEntity);
            given(modelMapper.map(savedEntity, UserResponse.class)).willReturn(expectedDto);

            // when
            UserResponse result = userService.createUser(request);

            // then — the returned DTO has to come from the saved entity, since the id only
            // exists after the sequence assigned it during save
            assertThat(result).isEqualTo(expectedDto);
            assertThat(result.getId()).isEqualTo(11L);

            then(userRepository).should().save(entity);
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping the request fails")
        void should_throwRuntimeException_whenRequestMappingFails() {
            // given
            UserRequest request = userRequest("Leanne Graham");
            given(modelMapper.map(request, UserEntity.class)).willThrow(mappingFailure());

            // when / then
            assertThatThrownBy(() -> userService.createUser(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Created fail")
                    .hasCauseInstanceOf(MappingException.class);

            // It failed before reaching the database, so nothing may be saved
            then(userRepository).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when saving fails")
        void should_throwRuntimeException_whenSaveFails() {
            // given
            UserRequest request = userRequest("Leanne Graham");
            UserEntity entity = userEntity(null, "Leanne Graham");

            given(modelMapper.map(request, UserEntity.class)).willReturn(entity);
            willThrow(new DataIntegrityViolationException("duplicate username"))
                    .given(userRepository).save(entity);

            // when / then
            assertThatThrownBy(() -> userService.createUser(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Created fail")
                    .hasCauseInstanceOf(DataIntegrityViolationException.class);

            // Only the inbound mapping ran; the outbound one was never reached
            then(modelMapper).should().map(request, UserEntity.class);
            then(modelMapper).shouldHaveNoMoreInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping the response fails")
        void should_throwRuntimeException_whenResponseMappingFails() {
            // given
            UserRequest request = userRequest("Leanne Graham");
            UserEntity entity = userEntity(null, "Leanne Graham");
            UserEntity savedEntity = userEntity(11L, "Leanne Graham");

            given(modelMapper.map(request, UserEntity.class)).willReturn(entity);
            given(userRepository.save(entity)).willReturn(savedEntity);
            given(modelMapper.map(savedEntity, UserResponse.class)).willThrow(mappingFailure());

            // when / then
            assertThatThrownBy(() -> userService.createUser(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Created fail")
                    .hasCauseInstanceOf(MappingException.class);

            // The insert did happen before the failure. Spring rolls it back because the
            // method is @Transactional and the exception is unchecked, but that rollback
            // is not observable here — proving it needs an integration test on a real
            // database. All this test can prove is that save() was reached.
            then(userRepository).should().save(entity);
        }
    }

    @Nested
    @DisplayName("putUser()")
    class PutUser {

        @Test
        @DisplayName("returns the response built from the saved entity when the user exists")
        void should_returnUpdatedUserResponse_whenUserExists() {
            // given
            UserRequest request = userRequest("Updated Name");
            UserEntity current = userEntity(1L, "Leanne Graham");
            UserEntity savedEntity = userEntity(1L, "Updated Name");
            UserResponse expectedResponse = userResponse(1L, "Updated Name");

            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(current));
            willDoNothing().given(modelMapper).map(request, current);
            given(userRepository.save(current)).willReturn(savedEntity);
            given(modelMapper.map(savedEntity, UserResponse.class)).willReturn(expectedResponse);

            // when
            UserResponse result = userService.putUser(1L, request);

            // then
            assertThat(result).isEqualTo(expectedResponse);

            // The request is written onto the row that was loaded, not onto a fresh
            // entity: that is what carries the id, and with it the fields UserRequest
            // cannot express. Mapping into a new object would save an entity with a
            // null id, which save() turns into an insert.
            then(modelMapper).should().map(request, current);
            then(userRepository).should().save(entityCaptor.capture());
            assertThat(entityCaptor.getValue()).isSameAs(current);
        }

        @Test
        @DisplayName("throws ResourceNotFoundException when the user does not exist")
        void should_throwResourceNotFoundException_whenUserDoesNotExist() {
            // given
            given(userRepository.findByIdAndDeletedAtIsNull(MISSING_ID)).willReturn(Optional.empty());

            // when / then
            assertThatThrownBy(() -> userService.putUser(MISSING_ID, userRequest("Updated Name")))
                    .isExactlyInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("User id " + MISSING_ID + " not found")
                    .hasNoCause();

            // A PUT against a missing id must not turn into an insert
            then(userRepository).should(never()).save(any(UserEntity.class));
            then(modelMapper).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping the request fails")
        void should_throwRuntimeException_whenRequestMappingFails() {
            // given
            UserRequest request = userRequest("Updated Name");
            UserEntity current = userEntity(1L, "Leanne Graham");

            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(current));
            willThrow(mappingFailure()).given(modelMapper).map(request, current);

            // when / then
            assertThatThrownBy(() -> userService.putUser(1L, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Put User fail")
                    .hasCauseInstanceOf(MappingException.class);

            // The mapping writes straight onto the loaded row, so a half-applied request
            // must never reach the database
            then(userRepository).should(never()).save(any(UserEntity.class));
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when saving fails")
        void should_throwRuntimeException_whenSaveFails() {
            // given
            UserRequest request = userRequest("Updated Name");
            UserEntity current = userEntity(1L, "Leanne Graham");

            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(current));
            willDoNothing().given(modelMapper).map(request, current);
            willThrow(new DataIntegrityViolationException("duplicate username"))
                    .given(userRepository).save(current);

            // when / then
            assertThatThrownBy(() -> userService.putUser(1L, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Put User fail")
                    .hasCauseInstanceOf(DataIntegrityViolationException.class);

            // Only the inbound mapping ran; the outbound one was never reached
            then(modelMapper).should().map(request, current);
            then(modelMapper).shouldHaveNoMoreInteractions();
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when mapping the response fails")
        void should_throwRuntimeException_whenResponseMappingFails() {
            // given
            UserRequest request = userRequest("Updated Name");
            UserEntity current = userEntity(1L, "Leanne Graham");
            UserEntity savedEntity = userEntity(1L, "Updated Name");

            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(current));
            willDoNothing().given(modelMapper).map(request, current);
            given(userRepository.save(current)).willReturn(savedEntity);
            given(modelMapper.map(savedEntity, UserResponse.class)).willThrow(mappingFailure());

            // when / then
            assertThatThrownBy(() -> userService.putUser(1L, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Put User fail")
                    .hasCauseInstanceOf(MappingException.class);
        }
    }

    @Nested
    @DisplayName("delete()")
    class Delete {

        @Test
        @DisplayName("stamps deletedAt with the current time when the user exists")
        void should_stampDeletedAt_whenUserExists() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(entity));

            // when
            userService.delete(1L);

            // then — the value comes from Instant.now() inside the service, so the test
            // only asserts that it was stamped, not what it was stamped with
            then(userRepository).should().save(entityCaptor.capture());
            assertThat(entityCaptor.getValue().getDeletedAt()).isNotNull();
        }

        @Test
        @DisplayName("never removes the row from the table")
        void should_neverHardDeleteRow_whenDeletingUser() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(entity));

            // when
            userService.delete(1L);

            // then — this is the whole point of soft delete. Going back to
            // repository.delete() would lose the user's data permanently.
            then(userRepository).should(never()).delete(any(UserEntity.class));
            then(userRepository).should(never()).deleteById(anyLong());
        }

        @Test
        @DisplayName("throws ResourceNotFoundException when the user does not exist")
        void should_throwResourceNotFoundException_whenUserDoesNotExist() {
            // given — an id that was already soft deleted looks exactly like one that
            // never existed, because the query filters deleted rows out
            given(userRepository.findByIdAndDeletedAtIsNull(MISSING_ID)).willReturn(Optional.empty());

            // when / then
            assertThatThrownBy(() -> userService.delete(MISSING_ID))
                    .isExactlyInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("User id " + MISSING_ID + " not found")
                    .hasNoCause();

            then(userRepository).should(never()).save(any(UserEntity.class));
        }

        @Test
        @DisplayName("wraps the failure in a RuntimeException when saving fails")
        void should_throwRuntimeException_whenSaveFails() {
            // given
            UserEntity entity = userEntity(1L, "Leanne Graham");
            given(userRepository.findByIdAndDeletedAtIsNull(1L)).willReturn(Optional.of(entity));
            willThrow(new DataAccessResourceFailureException("database is down"))
                    .given(userRepository).save(any(UserEntity.class));

            // when / then
            assertThatThrownBy(() -> userService.delete(1L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Delete User fail")
                    .hasCauseInstanceOf(DataAccessResourceFailureException.class);

            // delete() never maps anything, in either direction
            then(modelMapper).shouldHaveNoInteractions();
        }
    }

    private static MappingException mappingFailure() {
        return new MappingException(List.of(new ErrorMessage("mapping failed")));
    }

    private UserEntity userEntity(Long id, String name) {
        UserEntity entity = new UserEntity();
        entity.setId(id);
        entity.setName(name);
        return entity;
    }

    private UserRequest userRequest(String name) {
        return UserRequest.builder().name(name).build();
    }

    private UserResponse userResponse(Long id, String name) {
        return UserResponse.builder().id(id).name(name).build();
    }
}

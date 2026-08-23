package com.example.springbootproject.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserDTO;
import com.example.springbootproject.entity.UserEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.modelmapper.ModelMapper;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


@ExtendWith(MockitoExtension.class)
class UserServiceTests {

    private static final long EXISTING_ID = 1L;
    private static final long MISSING_ID = 999L;

    @Mock
    private ModelMapper modelMapper;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(new ObjectMapper(), modelMapper);
        userService.loadSeedData();
    }

    private UserDTO request() {
        return UserDTO.builder()
                .name("Somchai Jaidee")
                .username("somchai")
                .email("somchai@example.com")
                .build();
    }

    // ------------------------------------------------------------------ findAll

    @Test
    @DisplayName("findAll: success — map ทุกตัวใน store แล้วคืนเป็น list")
    void findAll_retrieveAllUser_SuccessAndReturnAllUser() {
        // Given: store มี user จาก seed 10 คน และ ModelMapper แปลง entity เป็น DTO ได้ปกติ
        UserDTO mapped = request();
        given(modelMapper.map(any(UserEntity.class), eq(UserDTO.class))).willReturn(mapped);

        // When
        List<UserDTO> result = userService.findAll();

        // Then
        assertThat(result).hasSize(10).containsOnly(mapped);
        then(modelMapper).should(times(10)).map(any(UserEntity.class), eq(UserDTO.class));
    }

    @Test
    @DisplayName("findAll: exception — ModelMapper พังแล้วห่อเป็น RuntimeException")
    void findAll_mappingFail_ThrowRuntimeException() {
        // Given: ModelMapper โยน exception ตอนแปลง
        given(modelMapper.map(any(UserEntity.class), eq(UserDTO.class)))
                .willThrow(new IllegalStateException("mapping error"));

        // When / Then
        assertThatThrownBy(() -> userService.findAll())
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Cannot get all user")
                .hasRootCauseMessage("mapping error");
    }

    // -------------------------------------------------------------- findUserById

    @Test
    @DisplayName("findUserById: success — เจอใน store แล้วคืน DTO ที่ map แล้ว")
    void findUserById_retrieveUserById_SuccessAndReturnUser() {
        // Given: id 1 มีอยู่ใน store และ ModelMapper คืน DTO ที่เตรียมไว้
        UserDTO expected = request();
        given(modelMapper.map(any(UserEntity.class), eq(UserDTO.class))).willReturn(expected);

        // When
        UserDTO result = userService.findUserById(EXISTING_ID);

        // Then
        assertThat(result).isSameAs(expected);
        then(modelMapper).should().map(any(UserEntity.class), eq(UserDTO.class));
    }

    @Test
    @DisplayName("findUserById: exception — ไม่เจอ id โยน ResourceNotFoundException")
    void findUserById_userIdNotExist_ThrowResourceNotFoundException() {
        // Given: id 999 ไม่มีใน store

        // When / Then
        assertThatThrownBy(() -> userService.findUserById(MISSING_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_ID));

        then(modelMapper).should(never()).map(any(UserEntity.class), eq(UserDTO.class));
    }

    // ---------------------------------------------------------------- createUser

    @Test
    @DisplayName("createUser: success — แจก id ต่อจาก seed แล้วเก็บลง store")
    void createUser_createNewUser_SuccessAndReturnCreatedUser() {
        // Given: request ใหม่ และ ModelMapper แปลง DTO เป็น entity แล้วแปลงกลับได้
        UserDTO request = request();
        UserEntity entity = new UserEntity();
        UserDTO response = request();
        given(modelMapper.map(request, UserEntity.class)).willReturn(entity);
        given(modelMapper.map(entity, UserDTO.class)).willReturn(response);

        // When
        UserDTO result = userService.createUser(request);

        // Then: id ตัวถัดจาก seed คือ 11 และของใหม่อยู่ใน store จริง
        assertThat(result).isSameAs(response);
        assertThat(entity.getId()).isEqualTo(11L);
        given(modelMapper.map(any(UserEntity.class), eq(UserDTO.class))).willReturn(response);
        assertThat(userService.findAll()).hasSize(11);
    }

    @Test
    @DisplayName("createUser: exception — map เป็น entity ไม่ได้ ห่อเป็น RuntimeException")
    void createUser_mappingFail_ThrowRuntimeException() {
        // Given: ModelMapper พังตอนแปลง DTO เป็น entity
        UserDTO request = request();
        given(modelMapper.map(request, UserEntity.class))
                .willThrow(new IllegalArgumentException("bad request"));

        // When / Then
        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Created fail")
                .hasRootCauseMessage("bad request");
    }

    // ------------------------------------------------------------------- putUser

    @Test
    @DisplayName("putUser: success — แทนที่ของเดิมโดยคง id ไว้")
    void putUser_updateExistingUser_SuccessAndReturnUpdatedUser() {
        // Given: id 1 มีอยู่ และ ModelMapper แปลงไป-กลับได้
        UserDTO request = request();
        UserEntity entity = new UserEntity();
        UserDTO response = request();
        given(modelMapper.map(request, UserEntity.class)).willReturn(entity);
        given(modelMapper.map(entity, UserDTO.class)).willReturn(response);

        // When
        UserDTO result = userService.putUser(EXISTING_ID, request);

        // Then: id เดิมถูกคงไว้ ไม่ได้แจกใหม่ และจำนวนใน store เท่าเดิม
        assertThat(result).isSameAs(response);
        assertThat(entity.getId()).isEqualTo(EXISTING_ID);
        given(modelMapper.map(any(UserEntity.class), eq(UserDTO.class))).willReturn(response);
        assertThat(userService.findAll()).hasSize(10);
    }

    @Test
    @DisplayName("putUser: exception — ไม่เจอ id โยน ResourceNotFoundException")
    void putUser_userIdNotExist_ThrowResourceNotFoundException() {
        // Given: id 999 ไม่มีใน store
        UserDTO request = request();

        // When / Then
        assertThatThrownBy(() -> userService.putUser(MISSING_ID, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_ID));

        then(modelMapper).should(never()).map(request, UserEntity.class);
    }

    // -------------------------------------------------------------------- delete

    @Test
    @DisplayName("delete: success — เอาออกจาก store จริง")
    void delete_deleteExistingUser_SuccessAndRemoveFromStore() {
        // Given: id 1 มีอยู่ใน store

        // When
        userService.delete(EXISTING_ID);

        // Then: หาไม่เจออีกแล้ว
        assertThatThrownBy(() -> userService.findUserById(EXISTING_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete: exception — ไม่เจอ id โยน ResourceNotFoundException")
    void delete_userIdNotExist_ThrowResourceNotFoundException() {
        // Given: id 999 ไม่มีใน store

        // When / Then
        assertThatThrownBy(() -> userService.delete(MISSING_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_ID));
    }
}

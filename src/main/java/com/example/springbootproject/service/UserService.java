package com.example.springbootproject.service;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserRequest;
import com.example.springbootproject.dto.UserResponse;
import com.example.springbootproject.entity.UserEntity;
import com.example.springbootproject.repository.UserRepository;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Service
public class UserService {

    private final UserRepository userRepository;
    private final ModelMapper modelMapper;

    public UserService(UserRepository userRepository, ModelMapper modelMapper) {
        this.userRepository = userRepository;
        this.modelMapper = modelMapper;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll(){
        try {
            List<UserResponse> users = userRepository.findAllByDeletedAtIsNull(Sort.by(Sort.Direction.ASC, "id")).stream()
                    .map(user -> modelMapper.map(user, UserResponse.class))
                    .toList();
            log.info("UserService.findAll(): Find all user success, total = {}", users.size());
            return users;
        } catch (Exception e) {
            log.error("UserService.findAll(): Cannot get all user", e);
            throw new RuntimeException("Cannot get all user", e);
        }
    }

    @Transactional(readOnly = true)
    public UserResponse findUserById(long id){
        try {
            UserResponse user = modelMapper.map(requireUser(id), UserResponse.class);
            log.info("UserService.findUserById(): Find user by id = {} success", id);
            return user;
        } catch (ResourceNotFoundException e) {
            log.error("UserService.findUserById(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.findUserById(): Cannot get user by id = {}", id, e);
            throw new RuntimeException("Cannot get user by id", e);
        }
    }

    @Transactional
    public UserResponse createUser(UserRequest request){
        try {
            UserEntity user = modelMapper.map(request, UserEntity.class);
            UserEntity saved = userRepository.save(user);
            log.info("UserService.createUser(): Create user success, id = {}", saved.getId());
            return modelMapper.map(saved, UserResponse.class);
        } catch (Exception e) {
            log.error("UserService.createUser(): Created fail, username = {}", request.getUsername(), e);
            throw new RuntimeException("Created fail", e);
        }
    }

    /** Replaces the whole record (PUT) — any field not sent becomes null */
    @Transactional
    public UserResponse putUser(long id, UserRequest request){
        try {
            UserEntity current = requireUser(id);
            // Maps onto the row that was just loaded instead of building a new entity:
            // the id comes along with it, and deletedAt — which UserRequest has no way of
            // carrying — keeps whatever the row already held.
            modelMapper.map(request, current);
            UserEntity saved = userRepository.save(current);
            log.info("UserService.putUser(): Put user id = {} success", id);
            return modelMapper.map(saved, UserResponse.class);
        } catch (ResourceNotFoundException e) {
            log.error("UserService.putUser(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.putUser(): Put User fail, id = {}", id, e);
            throw new RuntimeException("Put User fail", e);
        }
    }

    /** Soft delete — only stamps the time, the row stays in the table and can be restored */
    @Transactional
    public void delete(long id) {
        try {
            UserEntity user = requireUser(id);
            user.setDeletedAt(Instant.now());
            userRepository.save(user);
            log.info("UserService.delete(): Soft delete user id = {} success", id);
        } catch (ResourceNotFoundException e) {
            log.error("UserService.delete(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.delete(): Delete User fail, id = {}", id, e);
            throw new RuntimeException("Delete User fail", e);
        }
    }

    private UserEntity requireUser(long id) {
        return userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("User id " + id + " not found"));
    }
}

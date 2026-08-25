package com.example.springbootproject.service;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserDTO;
import com.example.springbootproject.entity.UserEntity;
import com.example.springbootproject.repository.UserRepository;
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
    public List<UserDTO> findAll(){
        try {
            List<UserDTO> users = userRepository.findAllByDeletedAtIsNull(Sort.by(Sort.Direction.ASC, "id")).stream()
                    .map(user -> modelMapper.map(user, UserDTO.class))
                    .toList();
            log.info("UserService.findAll(): Find all user success, total = {}", users.size());
            return users;
        } catch (Exception e) {
            log.error("UserService.findAll(): Cannot get all user", e);
            throw new RuntimeException("Cannot get all user", e);
        }
    }

    @Transactional(readOnly = true)
    public UserDTO findUserById(long id){
        try {
            UserDTO user = modelMapper.map(requireUser(id), UserDTO.class);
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
    public UserDTO createUser(UserDTO request){
        try {
            UserEntity user = modelMapper.map(request, UserEntity.class);
            // The id always comes from the sequence; discard whatever the client sent
            user.setId(null);
            UserEntity saved = userRepository.save(user);
            log.info("UserService.createUser(): Create user success, id = {}", saved.getId());
            return modelMapper.map(saved, UserDTO.class);
        } catch (Exception e) {
            log.error("UserService.createUser(): Created fail, username = {}", request.getUsername(), e);
            throw new RuntimeException("Created fail", e);
        }
    }

    /** Replaces the whole record (PUT) — any field not sent becomes null */
    @Transactional
    public UserDTO putUser(long id, UserDTO request){
        try {
            UserEntity current = requireUser(id);
            UserEntity user = modelMapper.map(request, UserEntity.class);
            user.setId(id);
            // The request has no such field; without carrying it over, every PUT would reset it to null
            user.setDeletedAt(current.getDeletedAt());
            UserEntity saved = userRepository.save(user);
            log.info("UserService.putUser(): Put user id = {} success", id);
            return modelMapper.map(saved, UserDTO.class);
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

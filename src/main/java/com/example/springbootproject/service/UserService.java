package com.example.springbootproject.service;

import com.example.springbootproject.common.ResourceNotFoundException;
import com.example.springbootproject.dto.UserDTO;
import com.example.springbootproject.entity.UserEntity;
import com.example.springbootproject.repository.UserRepository;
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
            List<UserDTO> users = userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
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
            // id เป็นของ sequence เสมอ ที่ client ส่งมาโยนทิ้ง
            user.setId(null);
            UserEntity saved = userRepository.save(user);
            log.info("UserService.createUser(): Create user success, id = {}", saved.getId());
            return modelMapper.map(saved, UserDTO.class);
        } catch (Exception e) {
            log.error("UserService.createUser(): Created fail, username = {}", request.getUsername(), e);
            throw new RuntimeException("Created fail", e);
        }
    }

    /** แทนที่ข้อมูลทั้งก้อน (PUT) — field ที่ไม่ส่งมาจะกลายเป็น null */
    @Transactional
    public UserDTO putUser(long id, UserDTO request){
        try {
            requireUser(id);
            UserEntity user = modelMapper.map(request, UserEntity.class);
            user.setId(id);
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

    @Transactional
    public void delete(long id) {
        try {
            userRepository.delete(requireUser(id));
            log.info("UserService.delete(): Delete user id = {} success", id);
        } catch (ResourceNotFoundException e) {
            log.error("UserService.delete(): User id = {} not found", id);
            throw e;
        } catch (Exception e) {
            log.error("UserService.delete(): Delete User fail, id = {}", id, e);
            throw new RuntimeException("Delete User fail", e);
        }
    }

    private UserEntity requireUser(long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ไม่พบ user id " + id));
    }
}

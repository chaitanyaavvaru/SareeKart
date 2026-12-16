package com.sareekart.service;

import com.sareekart.dto.address.AddressRequest;
import com.sareekart.dto.address.AddressResponse;
import com.sareekart.entity.Address;
import com.sareekart.entity.User;
import com.sareekart.entity.enums.AddressType;
import com.sareekart.exception.ResourceNotFoundException;
import com.sareekart.repository.AddressRepository;
import com.sareekart.repository.UserRepository;
import com.sareekart.util.NullSafety;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<AddressResponse> getUserAddresses(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));
        List<Address> addresses = addressRepository.findByUserId(user.getId());
        return addresses.stream()
            .map(AddressResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AddressResponse getDefaultAddress(String userEmail, AddressType type) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));
        return addressRepository.findByUserIdAndIsDefaultTrue(user.getId())
            .map(AddressResponse::from)
            .orElse(null);
    }

    @Transactional
    public AddressResponse addAddress(String userEmail, AddressRequest request) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        // If this is set as default, unset other defaults of same type
        if (Boolean.TRUE.equals(request.getIsDefault())) {
            addressRepository.findByUserIdAndType(user.getId(), request.getType())
                .stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsDefault()))
                .forEach(addr -> {
                    addr.setIsDefault(false);
                    addressRepository.save(addr);
                });
        }

        Address address = new Address();
        address.setUser(user);
        address.setType(request.getType() != null ? request.getType() : AddressType.SHIPPING);
        address.setName(request.getName());
        address.setPhone(request.getPhone());
        address.setLine1(request.getLine1());
        address.setLine2(request.getLine2());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPincode(request.getPincode());
        address.setCountry(request.getCountry() != null ? request.getCountry() : "India");
        address.setIsDefault(Boolean.TRUE.equals(request.getIsDefault()));

        address = addressRepository.save(address);
        log.info("Added address for user: {}", userEmail);
        return AddressResponse.from(address);
    }

    @Transactional
    public AddressResponse updateAddress(String userEmail, Long addressId, AddressRequest request) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Long nonNullAddressId = NullSafety.requireNonNull(addressId, "addressId");
        Address address = addressRepository.findById(nonNullAddressId)
            .orElseThrow(() -> new ResourceNotFoundException("Address", "id", nonNullAddressId));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Address", "id", nonNullAddressId);
        }

        // If this is set as default, unset other defaults of same type
        if (Boolean.TRUE.equals(request.getIsDefault()) && !Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.findByUserIdAndType(user.getId(), request.getType())
                .stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsDefault()))
                .forEach(addr -> {
                    addr.setIsDefault(false);
                    addressRepository.save(addr);
                });
        }

        address.setType(request.getType());
        address.setName(request.getName());
        address.setPhone(request.getPhone());
        address.setLine1(request.getLine1());
        address.setLine2(request.getLine2());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPincode(request.getPincode());
        address.setCountry(request.getCountry());
        address.setIsDefault(request.getIsDefault());

        address = addressRepository.save(address);
        log.info("Updated address for user: {}", userEmail);
        return AddressResponse.from(address);
    }

    @Transactional
    public void deleteAddress(String userEmail, Long addressId) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Long nonNullAddressId = NullSafety.requireNonNull(addressId, "addressId");
        Address address = addressRepository.findById(nonNullAddressId)
            .orElseThrow(() -> new ResourceNotFoundException("Address", "id", nonNullAddressId));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Address", "id", nonNullAddressId);
        }

        addressRepository.delete(NullSafety.requirePresent(address, "Address must not be null"));
        log.info("Deleted address for user: {}", userEmail);
    }

    @Transactional
    public AddressResponse setDefaultAddress(String userEmail, Long addressId) {
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Long nonNullAddressId = NullSafety.requireNonNull(addressId, "addressId");
        Address address = addressRepository.findById(nonNullAddressId)
            .orElseThrow(() -> new ResourceNotFoundException("Address", "id", nonNullAddressId));

        if (!address.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("Address", "id", nonNullAddressId);
        }

        // Unset other defaults of same type
        addressRepository.findByUserIdAndType(user.getId(), address.getType())
            .stream()
            .filter(a -> Boolean.TRUE.equals(a.getIsDefault()))
            .forEach(addr -> {
                addr.setIsDefault(false);
                addressRepository.save(addr);
            });

        address.setIsDefault(true);
        address = addressRepository.save(address);
        log.info("Set default address for user: {}", userEmail);
        return AddressResponse.from(address);
    }
}
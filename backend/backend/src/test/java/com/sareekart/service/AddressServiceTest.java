package com.sareekart.service;

import com.sareekart.dto.address.AddressRequest;
import com.sareekart.dto.address.AddressResponse;
import com.sareekart.entity.Address;
import com.sareekart.entity.User;
import com.sareekart.entity.enums.AddressType;
import com.sareekart.repository.AddressRepository;
import com.sareekart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.lang.NonNull;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock private AddressRepository addressRepository;
    @Mock private UserRepository userRepository;

    private AddressService addressService;

    private User testUser;

    @BeforeEach
    void setUp() {
        addressService = new AddressService(addressRepository, userRepository);

        testUser = new User();
        testUser.setId(10L);
        testUser.setEmail("customer@sareekart.com");
        testUser.setFirstName("Meera");
        testUser.setLastName("Deshmukh");
    }

    @Test
    @DisplayName("getUserAddresses returns all addresses for user")
    void getUserAddresses_success() {
        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));

        Address a1 = new Address();
        a1.setId(1L);
        a1.setUser(testUser);
        a1.setName("Meera Deshmukh");
        a1.setPhone("9876543210");
        a1.setLine1("Flat 402, Lotus Heights");
        a1.setCity("Mumbai");
        a1.setState("Maharashtra");
        a1.setPincode("400001");
        a1.setType(AddressType.SHIPPING);
        a1.setIsDefault(true);

        when(addressRepository.findByUserId(10L)).thenReturn(List.of(a1));

        List<AddressResponse> results = addressService.getUserAddresses("customer@sareekart.com");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getName()).isEqualTo("Meera Deshmukh");
        assertThat(results.get(0).getCity()).isEqualTo("Mumbai");
        assertThat(results.get(0).getIsDefault()).isTrue();
    }

    @SuppressWarnings("null")
    @NonNull
    private static Address anyAddress() {
        return any(Address.class);
    }

    @Test
    @DisplayName("addAddress creates new address and handles default flag")
    void addAddress_success() {
        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByUserIdAndType(10L, AddressType.SHIPPING)).thenReturn(List.of());
        when(addressRepository.save(anyAddress())).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            a.setId(5L);
            return a;
        });

        AddressRequest request = AddressRequest.builder()
                .type(AddressType.SHIPPING)
                .name("Meera Deshmukh")
                .phone("9876543210")
                .line1("Bandra West")
                .city("Mumbai")
                .state("Maharashtra")
                .pincode("400050")
                .isDefault(true)
                .build();

        AddressResponse response = addressService.addAddress("customer@sareekart.com", request);
        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getName()).isEqualTo("Meera Deshmukh");
        assertThat(response.getIsDefault()).isTrue();
    }

    @Test
    @DisplayName("deleteAddress removes user address")
    void deleteAddress_success() {
        Address a = new Address();
        a.setId(3L);
        a.setUser(testUser);

        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findById(3L)).thenReturn(Optional.of(a));

        addressService.deleteAddress("customer@sareekart.com", 3L);
        verify(addressRepository).delete(a);
    }
}

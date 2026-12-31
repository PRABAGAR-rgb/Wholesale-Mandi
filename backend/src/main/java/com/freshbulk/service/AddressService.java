package com.freshbulk.service;

import com.freshbulk.dto.address.AddressDto;
import com.freshbulk.dto.address.AddressRequest;
import com.freshbulk.entity.Address;
import com.freshbulk.entity.User;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.AddressRepository;
import com.freshbulk.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class AddressService {

    private static final Pattern INDIAN_PIN_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    public AddressService(AddressRepository addressRepository, UserRepository userRepository) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AddressDto> getUserAddresses(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId)
                .stream()
                .map(DtoMapper::toAddressDto)
                .toList();
    }

    @Transactional
    public AddressDto createAddress(Long userId, AddressRequest req) {
        validatePostalCode(req.getCountry(), req.getPostalCode());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean hasExisting = addressRepository.countByUserId(userId) > 0;
        boolean makeDefault = req.isDefault() || !hasExisting;
        if (makeDefault && hasExisting) {
            addressRepository.clearDefaultForUser(userId);
        }

        Address address = new Address();
        address.setUser(user);
        applyFields(address, req);
        address.setDefault(makeDefault);

        return DtoMapper.toAddressDto(addressRepository.save(address));
    }

    @Transactional
    public AddressDto updateAddress(Long addressId, Long userId, AddressRequest req) {
        validatePostalCode(req.getCountry(), req.getPostalCode());
        Address address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));

        if (req.isDefault() && !address.isDefault()) {
            addressRepository.clearDefaultForUser(userId);
            address.setDefault(true);
        }
        applyFields(address, req);

        return DtoMapper.toAddressDto(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long addressId, Long userId) {
        Address address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        boolean wasDefault = address.isDefault();
        addressRepository.delete(address);

        if (wasDefault) {
            List<Address> remaining = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
            if (!remaining.isEmpty()) {
                Address nextDefault = remaining.get(0);
                nextDefault.setDefault(true);
                addressRepository.save(nextDefault);
            }
        }
    }

    @Transactional
    public AddressDto setDefaultAddress(Long addressId, Long userId) {
        Address address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        addressRepository.clearDefaultForUser(userId);
        address.setDefault(true);
        return DtoMapper.toAddressDto(addressRepository.save(address));
    }

    private void validatePostalCode(String country, String postalCode) {
        if (country != null && "India".equalsIgnoreCase(country.trim())) {
            if (postalCode == null || !INDIAN_PIN_PATTERN.matcher(postalCode.trim()).matches()) {
                throw new BadRequestException("Indian postal code must be a valid 6-digit PIN code");
            }
        }
    }

    private void applyFields(Address address, AddressRequest req) {
        address.setAddressType(req.getAddressType());
        address.setRecipientName(req.getRecipientName().trim());
        address.setPhoneNumber(req.getPhoneNumber().trim());
        address.setAddressLine1(req.getAddressLine1().trim());
        address.setAddressLine2(StringUtils.hasText(req.getAddressLine2()) ? req.getAddressLine2().trim() : null);
        address.setLandmark(StringUtils.hasText(req.getLandmark()) ? req.getLandmark().trim() : null);
        address.setCity(req.getCity().trim());
        address.setDistrict(StringUtils.hasText(req.getDistrict()) ? req.getDistrict().trim() : null);
        address.setState(req.getState().trim());
        address.setPostalCode(req.getPostalCode().trim());
        address.setCountry(req.getCountry().trim());
        address.setLatitude(req.getLatitude());
        address.setLongitude(req.getLongitude());
    }
}

package com.freshbulk.service;

import com.freshbulk.dto.profile.BusinessProfileDto;
import com.freshbulk.dto.profile.UpdateBusinessProfileRequest;
import com.freshbulk.dto.user.UpdateProfileRequest;
import com.freshbulk.dto.user.UserProfileDto;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;

    @Transactional(readOnly = true)
    public UserProfileDto getPersonalProfile(Long userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return DtoMapper.toUserProfileDto(user, DtoMapper.extractSortedRoles(user));
    }

    @Transactional
    public UserProfileDto updatePersonalProfile(Long userId, UpdateProfileRequest req) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setFullName(req.getFullName().trim());
        String newPhone = req.getPhoneNumber().trim();
        if (!newPhone.equals(user.getPhoneNumber())) {
            user.setPhoneNumber(newPhone);
            user.setPhoneVerified(false);
        }

        user = userRepository.save(user);
        return DtoMapper.toUserProfileDto(user, DtoMapper.extractSortedRoles(user));
    }

    @Transactional(readOnly = true)
    public BusinessProfileDto getBusinessProfile(Long userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<RoleName> roles = DtoMapper.extractSortedRoles(user);

        if (roles.contains(RoleName.CUSTOMER)) {
            CustomerProfile cp = customerProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer business profile not found"));
            return DtoMapper.toCustomerBusinessDto(cp);
        }
        if (roles.contains(RoleName.SUPPLIER)) {
            SupplierProfile sp = supplierProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier profile not found"));
            return DtoMapper.toSupplierBusinessDto(sp);
        }
        if (roles.contains(RoleName.DELIVERY_PARTNER)) {
            DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found"));
            return DtoMapper.toDeliveryBusinessDto(dp);
        }

        throw new ResourceNotFoundException("No business profile exists for this account role");
    }

    @Transactional
    public BusinessProfileDto updateBusinessProfile(Long userId, UpdateBusinessProfileRequest req) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<RoleName> roles = DtoMapper.extractSortedRoles(user);

        if (roles.contains(RoleName.CUSTOMER)) {
            CustomerProfile cp = customerProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer business profile not found"));
            if (StringUtils.hasText(req.getBusinessName())) {
                cp.setBusinessName(req.getBusinessName().trim());
            }
            if (req.getBusinessType() != null) {
                cp.setBusinessType(req.getBusinessType());
            }
            if (StringUtils.hasText(req.getContactPerson())) {
                cp.setContactPerson(req.getContactPerson().trim());
            }
            if (StringUtils.hasText(req.getBusinessPhone())) {
                cp.setBusinessPhone(req.getBusinessPhone().trim());
            }
            return DtoMapper.toCustomerBusinessDto(customerProfileRepository.save(cp));
        }

        if (roles.contains(RoleName.SUPPLIER)) {
            SupplierProfile sp = supplierProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier profile not found"));
            if (StringUtils.hasText(req.getSupplierName())) {
                sp.setSupplierName(req.getSupplierName().trim());
            }
            if (req.getFarmName() != null) {
                sp.setFarmName(StringUtils.hasText(req.getFarmName()) ? req.getFarmName().trim() : null);
            }
            if (req.getDescription() != null) {
                sp.setDescription(req.getDescription().trim());
            }
            return DtoMapper.toSupplierBusinessDto(supplierProfileRepository.save(sp));
        }

        if (roles.contains(RoleName.DELIVERY_PARTNER)) {
            DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Delivery partner profile not found"));
            if (StringUtils.hasText(req.getVehicleType())) {
                dp.setVehicleType(req.getVehicleType().trim());
            }
            if (StringUtils.hasText(req.getVehicleNumber())) {
                dp.setVehicleNumber(req.getVehicleNumber().trim().toUpperCase(Locale.ROOT));
            }
            if (req.getAvailabilityStatus() != null) {
                dp.setAvailabilityStatus(req.getAvailabilityStatus());
            }
            return DtoMapper.toDeliveryBusinessDto(deliveryPartnerProfileRepository.save(dp));
        }

        throw new ResourceNotFoundException("No updatable business profile exists for this account role");
    }
}

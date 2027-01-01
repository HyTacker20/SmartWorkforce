package com.smartworkforce.venue.impl;

import com.smartworkforce.venue.*;
import com.smartworkforce.venue.dto.VenueRequest;
import com.smartworkforce.venue.dto.VenueResponse;
import com.smartworkforce.venue.exception.VenueAlreadyExistsException;
import com.smartworkforce.venue.exception.VenueNotFoundException;
import lombok.AllArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
public class VenueServiceImpl implements VenueService {

    private final VenueRepository venueRepository;
    private final VenueMapper venueMapper;

    @Override
    public List<VenueResponse> getVenues() {
        return venueRepository.findAll(Sort.by("name")).stream()
                .map(venueMapper::toResponse)
                .toList();
    }

    @Override
    public VenueResponse getVenue(Long venueId) {
        return venueMapper.toResponse(findVenue(venueId));
    }

    @Override
    @Transactional
    public VenueResponse createVenue(VenueRequest venueRequest) {
        String name = venueRequest.name().strip();
        if (venueRepository.existsByName(name)) {
            throw new VenueAlreadyExistsException(name);
        }

        Venue venue = new Venue(name, blankToNull(venueRequest.address()), ZoneId.of(venueRequest.timeZone()));
        return venueMapper.toResponse(saveWithUniqueName(venue));
    }

    @Override
    @Transactional
    public VenueResponse updateVenue(Long venueId, VenueRequest venueRequest) {
        Venue venue = findVenue(venueId);

        String name = venueRequest.name().strip();
        if (venueRepository.existsByNameAndIdNot(name, venueId)) {
            throw new VenueAlreadyExistsException(name);
        }

        venue.update(name, blankToNull(venueRequest.address()), ZoneId.of(venueRequest.timeZone()));
        return venueMapper.toResponse(saveWithUniqueName(venue));
    }

    @Override
    @Transactional
    public void deleteVenue(Long venueId) {
        venueRepository.delete(findVenue(venueId));
    }

    // A concurrent request can take the name after the existsByName check,
    // so flush here and let the unique constraint have the final say
    private Venue saveWithUniqueName(Venue venue) {
        try {
            return venueRepository.saveAndFlush(venue);
        } catch (DataIntegrityViolationException e) {
            throw new VenueAlreadyExistsException(venue.getName());
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private Venue findVenue(Long venueId) {
        return venueRepository.findById(venueId)
                .orElseThrow(() -> new VenueNotFoundException(venueId));
    }
}

package edu.campusshield.service;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.LocationResolution;
import edu.campusshield.domain.enums.LocationSignalSource;
import edu.campusshield.util.CryptoAndTimeUtils;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class LocationResolverService {

    public static final int DEFAULT_CORROBORATION_RADIUS_M = 150;
    public static final int DEFAULT_EMERGENCY_MATCH_RADIUS_M = 300;

    public record LocationSignal(
            double latitude,
            double longitude,
            LocationSignalSource source,
            OffsetDateTime capturedAt,
            Double accuracy) {}

    public record ResolvedLocation(
            LocationResolution resolution,
            LocationSignalSource source,
            Double signalLatitude,
            Double signalLongitude,
            Double signalAccuracyM,
            Integer distanceM,
            OffsetDateTime signalCapturedAt,
            String conflictNote) {}

    public CampusLocationEntity nearestVerifiedLocation(
            double latitude,
            double longitude,
            List<CampusLocationEntity> candidates) {
        CampusLocationEntity best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (CampusLocationEntity candidate : candidates) {
            if (candidate.getLatitude() == null || candidate.getLongitude() == null) {
                continue;
            }
            double distance = CryptoAndTimeUtils.haversineMetres(
                    latitude,
                    longitude,
                    candidate.getLatitude().doubleValue(),
                    candidate.getLongitude().doubleValue());
            if (distance <= DEFAULT_EMERGENCY_MATCH_RADIUS_M && distance < bestDist) {
                best = candidate;
                bestDist = distance;
            }
        }
        return best;
    }

    public ResolvedLocation resolve(
            CampusLocationEntity location,
            LocationSignal signal,
            int corroborationRadiusM) {
        boolean hasSurveyed = location.getCoordinateStatus() == CoordinateStatus.VERIFIED
                && location.getLatitude() != null
                && location.getLongitude() != null;

        if (!hasSurveyed) {
            if (signal != null && signal.source() == LocationSignalSource.DEVICE_GPS) {
                return new ResolvedLocation(
                        LocationResolution.UNRESOLVED,
                        signal.source(),
                        signal.latitude(),
                        signal.longitude(),
                        signal.accuracy(),
                        null,
                        signal.capturedAt(),
                        "Device GPS position recorded. This location has no verified surveyed coordinate yet, so no corroboration check could be made.");
            }
            return new ResolvedLocation(
                    LocationResolution.UNRESOLVED,
                    LocationSignalSource.LOCATION_DEFAULT,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "This campus location has no verified coordinate yet, so no position check could be made.");
        }

        if (signal == null) {
            return new ResolvedLocation(
                    LocationResolution.APPROXIMATE,
                    LocationSignalSource.LOCATION_DEFAULT,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);
        }

        double distance = CryptoAndTimeUtils.haversineMetres(
                signal.latitude(),
                signal.longitude(),
                location.getLatitude().doubleValue(),
                location.getLongitude().doubleValue());
        int distanceM = (int) Math.round(distance);

        if (distance <= corroborationRadiusM) {
            return new ResolvedLocation(
                    LocationResolution.CORROBORATED,
                    signal.source(),
                    signal.latitude(),
                    signal.longitude(),
                    signal.accuracy(),
                    distanceM,
                    signal.capturedAt(),
                    null);
        }

        String origin = switch (signal.source()) {
            case PHOTO_EXIF -> "The attached photograph's location data";
            case DEVICE_GPS -> "The reporting device's position";
            case LOCATION_DEFAULT -> "The available position data";
        };
        String note = String.format(
                "%s is about %d m from %s, which the reporter selected. Treat %s as the incident location. "
                        + "A difference like this is common and usually innocent: the reporter may have moved before reporting, "
                        + "the photograph may have been taken elsewhere or earlier, or the device's position may simply be inaccurate. "
                        + "Photo location data can also be edited, so it does not establish where a picture was taken.",
                origin, distanceM, location.getName(), location.getName());

        return new ResolvedLocation(
                LocationResolution.CONFLICTING,
                signal.source(),
                signal.latitude(),
                signal.longitude(),
                signal.accuracy(),
                distanceM,
                signal.capturedAt(),
                note);
    }
}

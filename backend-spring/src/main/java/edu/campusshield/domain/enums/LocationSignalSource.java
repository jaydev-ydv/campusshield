package edu.campusshield.domain.enums;

public enum LocationSignalSource implements PostgresEnum {
    PHOTO_EXIF("photo_exif"),
    DEVICE_GPS("device_gps"),
    LOCATION_DEFAULT("location_default");

    private final String value;

    LocationSignalSource(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}

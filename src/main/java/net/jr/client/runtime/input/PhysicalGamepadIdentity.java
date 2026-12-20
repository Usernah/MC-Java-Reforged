package net.jr.client.runtime.input;


record PhysicalGamepadIdentity(String modelKey, String serial, String path) {
    boolean sameController(PhysicalGamepadIdentity other) {
        if (!this.serial.isBlank() && !other.serial.isBlank()) {
            String serial = normalized(this.serial);
            String otherSerial = normalized(other.serial);
            if (!serial.isBlank() && serial.equals(otherSerial)) {
                return true;
            }
        }
        return this.modelKey.equals(other.modelKey)
            && !this.path.isBlank()
            && !other.path.isBlank()
            && this.path.equals(other.path);
    }

    private static String normalized(String value) {
        String normalized = value.replaceAll("[^A-Za-z0-9]", "")
            .toLowerCase(java.util.Locale.ROOT);
        return normalized.chars().allMatch(character -> character == '0') ? "" : normalized;
    }
}

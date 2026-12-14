package edu.weatherstation.shared.domain;

/** Quality state reported with an observation. Validation rules belong to the owning module. */
public enum DataQuality {
    VALID,
    SUSPECT,
    INVALID,
    UNKNOWN
}

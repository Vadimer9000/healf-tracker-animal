package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class WeightRulerConfig(
    val unit: WeightUnit,
    val step: Float,
    val min: Float,
    val max: Float,
    val defaultValue: Float
)

@Immutable
data class SpeciesPreset(
    val species: PetSpecies,
    val defaultWeightUnit: WeightUnit,
    val weightStep: Float,
    val weightMin: Float,
    val weightMax: Float,
    val defaultWeight: Float,
    val tempNormalMin: Float,
    val tempNormalMax: Float,
    val tempCautionMin: Float,
    val tempCautionMax: Float,
    val weightDropAlertPercent: Float,
    val weightDropWindowDays: Int,
    val sleepingRrMin: Int,
    val sleepingRrMax: Int,
    val defaultModules: Set<PetModule>
) {
    val tempNormalRange: ClosedFloatingPointRange<Float>
        get() = tempNormalMin..tempNormalMax

    val tempCautionRange: ClosedFloatingPointRange<Float>
        get() = tempCautionMin..tempCautionMax

    val sleepingRrRange: IntRange
        get() = sleepingRrMin..sleepingRrMax

    val weightRange: ClosedFloatingPointRange<Float>
        get() = weightMin..weightMax

    fun weightConfigFor(unit: WeightUnit): WeightRulerConfig {
        if (unit == defaultWeightUnit) {
            return WeightRulerConfig(
                unit = defaultWeightUnit,
                step = weightStep,
                min = weightMin,
                max = weightMax,
                defaultValue = defaultWeight
            )
        }
        return when (unit) {
            WeightUnit.GRAMS -> WeightRulerConfig(
                unit = WeightUnit.GRAMS,
                step = 5f,
                min = 50f,
                max = 5000f,
                defaultValue = 500f
            )
            WeightUnit.KILOGRAMS -> WeightRulerConfig(
                unit = WeightUnit.KILOGRAMS,
                step = 0.10f,
                min = 0.1f,
                max = 50.0f,
                defaultValue = 3.0f
            )
        }
    }
}

object SpeciesPresets {
    val cat = SpeciesPreset(
        species = PetSpecies.CAT,
        defaultWeightUnit = WeightUnit.KILOGRAMS,
        weightStep = 0.05f,
        weightMin = 0.2f,
        weightMax = 15.0f,
        defaultWeight = 4.2f,
        tempNormalMin = 38.0f,
        tempNormalMax = 39.2f,
        tempCautionMin = 37.5f,
        tempCautionMax = 39.5f,
        weightDropAlertPercent = 5.0f,
        weightDropWindowDays = 14,
        sleepingRrMin = 15,
        sleepingRrMax = 30,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.VACCINATIONS,
            PetModule.ANTIPARASITIC,
            PetModule.FOOD,
            PetModule.VET_VISITS
        )
    )

    val dog = SpeciesPreset(
        species = PetSpecies.DOG,
        defaultWeightUnit = WeightUnit.KILOGRAMS,
        weightStep = 0.10f,
        weightMin = 0.5f,
        weightMax = 80.0f,
        defaultWeight = 12.0f,
        tempNormalMin = 37.5f,
        tempNormalMax = 39.0f,
        tempCautionMin = 37.0f,
        tempCautionMax = 39.4f,
        weightDropAlertPercent = 5.0f,
        weightDropWindowDays = 14,
        sleepingRrMin = 15,
        sleepingRrMax = 30,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.VACCINATIONS,
            PetModule.ANTIPARASITIC,
            PetModule.FOOD,
            PetModule.VET_VISITS
        )
    )

    val rat = SpeciesPreset(
        species = PetSpecies.RAT,
        defaultWeightUnit = WeightUnit.GRAMS,
        weightStep = 1.0f,
        weightMin = 30f,
        weightMax = 1000f,
        defaultWeight = 420f,
        tempNormalMin = 37.5f,
        tempNormalMax = 38.5f,
        tempCautionMin = 37.0f,
        tempCautionMax = 39.0f,
        weightDropAlertPercent = 3.0f,
        weightDropWindowDays = 7,
        sleepingRrMin = 70,
        sleepingRrMax = 115,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.CAGE_CLEANING,
            PetModule.TEETH_CLAWS_BEAK,
            PetModule.VET_VISITS
        )
    )

    val guineaPig = SpeciesPreset(
        species = PetSpecies.GUINEA_PIG,
        defaultWeightUnit = WeightUnit.GRAMS,
        weightStep = 5.0f,
        weightMin = 100f,
        weightMax = 1800f,
        defaultWeight = 950f,
        tempNormalMin = 37.2f,
        tempNormalMax = 39.5f,
        tempCautionMin = 36.8f,
        tempCautionMax = 40.0f,
        weightDropAlertPercent = 3.0f,
        weightDropWindowDays = 7,
        sleepingRrMin = 40,
        sleepingRrMax = 100,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.VITAMIN_C,
            PetModule.CAGE_CLEANING,
            PetModule.TEETH_CLAWS_BEAK,
            PetModule.VET_VISITS
        )
    )

    val parrot = SpeciesPreset(
        species = PetSpecies.PARROT,
        defaultWeightUnit = WeightUnit.GRAMS,
        weightStep = 1.0f,
        weightMin = 20f,
        weightMax = 1500f,
        defaultWeight = 95f,
        tempNormalMin = 40.5f,
        tempNormalMax = 42.0f,
        tempCautionMin = 39.8f,
        tempCautionMax = 42.5f,
        weightDropAlertPercent = 3.0f,
        weightDropWindowDays = 7,
        sleepingRrMin = 40,
        sleepingRrMax = 85,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.MOLTING_DROPPINGS,
            PetModule.TEETH_CLAWS_BEAK,
            PetModule.VET_VISITS
        )
    )

    val custom = SpeciesPreset(
        species = PetSpecies.CUSTOM,
        defaultWeightUnit = WeightUnit.KILOGRAMS,
        weightStep = 0.10f,
        weightMin = 0.1f,
        weightMax = 50.0f,
        defaultWeight = 2.0f,
        tempNormalMin = 37.5f,
        tempNormalMax = 39.5f,
        tempCautionMin = 37.0f,
        tempCautionMax = 40.0f,
        weightDropAlertPercent = 5.0f,
        weightDropWindowDays = 14,
        sleepingRrMin = 20,
        sleepingRrMax = 60,
        defaultModules = linkedSetOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.SYMPTOMS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.VET_VISITS
        )
    )

    val all: List<SpeciesPreset> = listOf(cat, dog, rat, guineaPig, parrot, custom)

    fun forSpecies(species: PetSpecies): SpeciesPreset = when (species) {
        PetSpecies.CAT -> cat
        PetSpecies.DOG -> dog
        PetSpecies.RAT -> rat
        PetSpecies.GUINEA_PIG -> guineaPig
        PetSpecies.PARROT -> parrot
        PetSpecies.CUSTOM -> custom
    }

    /**
     * Modules recommended for the given species. Other species-specific modules
     * (e.g. Vitamin C or Molting/Droppings for a dog) are placed in the collapsed
     * "Модули других видов" section so users don't see irrelevant chips.
     */
    fun relevantModulesFor(species: PetSpecies): List<PetModule> = when (species) {
        PetSpecies.CAT, PetSpecies.DOG -> listOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.VET_VISITS,
            PetModule.MEDICATIONS,
            PetModule.VACCINATIONS,
            PetModule.ANTIPARASITIC,
            PetModule.FOOD
        )
        PetSpecies.RAT -> listOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.VET_VISITS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.CAGE_CLEANING,
            PetModule.TEETH_CLAWS_BEAK
        )
        PetSpecies.GUINEA_PIG -> listOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.VET_VISITS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.VITAMIN_C,
            PetModule.CAGE_CLEANING,
            PetModule.TEETH_CLAWS_BEAK
        )
        PetSpecies.PARROT -> listOf(
            PetModule.WEIGHT,
            PetModule.TEMPERATURE,
            PetModule.BREATHING_RR,
            PetModule.SYMPTOMS,
            PetModule.VET_VISITS,
            PetModule.MEDICATIONS,
            PetModule.FOOD,
            PetModule.MOLTING_DROPPINGS,
            PetModule.TEETH_CLAWS_BEAK
        )
        PetSpecies.CUSTOM -> PetModule.entries
    }

    fun otherSpeciesModulesFor(species: PetSpecies): List<PetModule> {
        val relevant = relevantModulesFor(species).toSet()
        return PetModule.entries.filterNot { it in relevant }
    }
}

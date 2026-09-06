package com.adnan.personallifetracker.feature.habits.domain
data class Habit(val id:String,val name:String,val notes:String?,val createdAt:Long,val updatedAt:Long,val archivedAt:Long?,val completions:List<String> = emptyList()) {
 val currentStreak:Int get(){ var d=java.time.LocalDate.now(); var n=0; while(completions.contains(d.toString())){n++;d=d.minusDays(1)};return n }
}

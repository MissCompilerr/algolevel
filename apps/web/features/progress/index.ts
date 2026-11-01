// Progress feature module (completion state, mastery level, streaks)
export interface UserProgress {
  algorithmSlug: string;
  masteryPercentage: number;
  completedDrills: number;
  totalDrills: number;
}


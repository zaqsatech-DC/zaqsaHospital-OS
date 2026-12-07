export interface PublicContentConfig {
  emptyState: {
    noCareOverview: string;
    noHeroImage: string;
    noCampusImage: string;
  };
  bookingOverview: {
    queue: string;
    slots: string;
  };
}

export declare const PUBLIC_CONTENT: PublicContentConfig;

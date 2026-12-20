<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class StatsResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'trips_count' => (int) $this->resource['trips_count'],

            /**
             * @var list<string>
             */
            'countries' => $this->resource['countries'],

            'total_distance' => (float) $this->resource['total_distance'],

            /**
             * @var array<string, float>
             */
            'distance_by_transport' => $this->resource['distance_by_transport'],

            'places_count' => (int) $this->resource['places_count'],
        ];
    }
}

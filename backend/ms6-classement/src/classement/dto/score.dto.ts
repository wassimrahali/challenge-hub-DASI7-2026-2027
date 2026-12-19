import { IsNumber, IsString, Matches, Max, MaxLength, Min } from 'class-validator';
import { Transform } from 'class-transformer';
import { ApiProperty } from '@nestjs/swagger';

export class ScoreDto {
  @ApiProperty({ example: '1' }) @Transform(({ value }) => String(value)) @Matches(/^[1-9][0-9]*$/) hackathonId!: string;
  @ApiProperty({ example: '1' }) @Transform(({ value }) => String(value)) @Matches(/^[1-9][0-9]*$/) equipeId!: string;
  @ApiProperty({ example: '2' }) @Transform(({ value }) => String(value)) @Matches(/^[1-9][0-9]*$/) problemeId!: string;
  @ApiProperty({ example: 'soumission-1' }) @IsString() @MaxLength(64) @Matches(/\S/) soumissionId!: string;
  @ApiProperty({ example: 100 }) @Transform(({ value }) => value === '' || value == null ? NaN : Number(value)) @IsNumber() @Min(0) @Max(100) pourcentage!: number;
}

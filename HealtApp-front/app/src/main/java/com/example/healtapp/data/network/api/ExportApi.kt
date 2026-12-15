package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.export.DoctorReportDto
import com.example.healtapp.data.network.dto.export.ExportReportDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareCreateDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareCreatedDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareCreateDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareCreatedDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareDto
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.DELETE
import retrofit2.http.Body
import retrofit2.http.Path
import retrofit2.http.POST
import retrofit2.http.DELETE
import retrofit2.http.Body
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface ExportApi {
    @GET("export/report")
    suspend fun getReport(@Query("days") days: Int = 30): ExportReportDto

    @GET("export/doctor-report")
    suspend fun getDoctorReport(
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("metrics") metrics: String,
    ): DoctorReportDto

    @POST("export/doctor-report/shares")
    suspend fun createDoctorReportShare(
        @Body request: DoctorReportShareCreateDto,
    ): DoctorReportShareCreatedDto

    @GET("export/doctor-report/shares")
    suspend fun getDoctorReportShares(): List<DoctorReportShareDto>

    @DELETE("export/doctor-report/shares/{shareId}")
    suspend fun revokeDoctorReportShare(@Path("shareId") shareId: Int)

    @POST("export/doctor-report/shares")
    suspend fun createDoctorReportShare(
        @Body request: DoctorReportShareCreateDto,
    ): DoctorReportShareCreatedDto

    @GET("export/doctor-report/shares")
    suspend fun getDoctorReportShares(): List<DoctorReportShareDto>

    @DELETE("export/doctor-report/shares/{shareId}")
    suspend fun revokeDoctorReportShare(@Path("shareId") shareId: Int)

    @Streaming
    @GET("export/csv")
    suspend fun getCsv(@Query("days") days: Int = 90): ResponseBody
}

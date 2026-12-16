package com.example.juntavecinosapp.data.remote

import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.GET
import com.example.juntavecinosapp.data.model.RestablecerRequest
import com.example.juntavecinosapp.data.model.RecuperarRequest
import com.example.juntavecinosapp.data.model.ActualizarUsuarioRequest
import com.example.juntavecinosapp.data.model.LoginRequest
import com.example.juntavecinosapp.data.model.RegistroRequest
import com.example.juntavecinosapp.data.model.UsuarioDto
import retrofit2.http.Body
import retrofit2.http.POST

// ms-admin (puerto 9091)
interface AdminApiService {
    @POST("auth/register")
    suspend fun registrar(@Body datos: RegistroRequest): UsuarioDto

    @POST("auth/login")
    suspend fun login(@Body datos: LoginRequest): UsuarioDto

    @POST("auth/recuperar")
    suspend fun solicitarCodigo(@Body datos: RecuperarRequest)

    @POST("auth/restablecer")
    suspend fun restablecerClave(@Body datos: RestablecerRequest)

    @GET("usuarios")
    suspend fun listarUsuarios(): List<UsuarioDto>

    @PUT("usuarios/{id}")
    suspend fun actualizarUsuario(
        @Path("id") id: Int,
        @Body cambios: ActualizarUsuarioRequest
    ): UsuarioDto
}

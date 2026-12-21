package com.hotelsbook.services.com_hotelsbook_services.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.mockito.ArgumentCaptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotelsbook.services.com_hotelsbook_services.config.SecurityConfig;
import com.hotelsbook.services.com_hotelsbook_services.dto.request.AddressRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.request.CityRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.request.HotelFilterRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.request.HotelRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.request.RoomTypeRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.response.AmenityResponseDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.response.HotelDetailResponseDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.response.HotelResponseDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.response.ReviewResponseDto;
import com.hotelsbook.services.com_hotelsbook_services.dto.response.RoomTypeResponseDto;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomTypeName;
import com.hotelsbook.services.com_hotelsbook_services.exception.EntityNotFoundException;
import com.hotelsbook.services.com_hotelsbook_services.service.HotelService;

@WebMvcTest(value = HotelController.class, properties = "jwt.secret=01234567890123456789012345678901")
@Import(SecurityConfig.class)
@WithMockUser(roles = "USER")
class HotelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private HotelService service;

    private HotelRequestDto request;
    private HotelResponseDto response;

    @BeforeEach
    void setUp() {
        CityRequestDto cityRequestDto = new CityRequestDto("Madrid", "España");
        AddressRequestDto addressRequestDto = new AddressRequestDto("Gran Vía", "12", "12345", cityRequestDto);

        RoomTypeRequestDto roomTypeRequestDto = new RoomTypeRequestDto(RoomTypeName.DOUBLE, 20);

        request = new HotelRequestDto(
                "Hotel Gran Vía",
                "Descripción",
                addressRequestDto,
                5,
                100,
                Set.of(roomTypeRequestDto),
                Set.of(1L));

        response = new HotelResponseDto(
                1L,
                "Hotel Gran Vía",
                "Descripción",
                5,
                100,
                Set.of(new RoomTypeResponseDto(1L, RoomTypeName.DOUBLE, 20)),
                Set.of(new AmenityResponseDto(1L, "Wi-Fi", "Alta velocidad")));
    }

    @Test
    void create_WhenValidRequest_ShouldReturn201Created() throws Exception {
        when(service.create(any(HotelRequestDto.class))).thenReturn(response);

        mockMvc.perform(post("/api/hotels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Hotel Gran Vía"))
                .andExpect(jsonPath("$.description").value("Descripción"))
                .andExpect(jsonPath("$.stars").value(5))
                .andExpect(jsonPath("$.capacity").value(100));

        verify(service).create(any(HotelRequestDto.class));
    }

    @Test
    void search_ShouldBindFiltersAndReturn200Ok() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        Page<HotelResponseDto> page = new PageImpl<>(List.of(response), pageable, 1);
        when(service.search(any(HotelFilterRequestDto.class), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/hotels")
                .param("stars", "5")
                .param("cityId", "7")
                .param("amenitiesId", "3")
                .param("name", "Grand")
                .param("hasSuite", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.size()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Hotel Gran Vía"));

        ArgumentCaptor<HotelFilterRequestDto> filterCaptor = ArgumentCaptor.forClass(HotelFilterRequestDto.class);
        verify(service).search(filterCaptor.capture(), any(Pageable.class));
        org.assertj.core.api.Assertions.assertThat(filterCaptor.getValue())
                .isEqualTo(new HotelFilterRequestDto(5, 7L, List.of(3L), "Grand", true));
    }

    @Test
    void search_WithUnknownSortProperty_ShouldReturn400() throws Exception {
        PropertyReferenceException exception = mock(PropertyReferenceException.class);
        when(exception.getPropertyName()).thenReturn("foo");
        when(service.search(any(HotelFilterRequestDto.class), any(Pageable.class)))
                .thenThrow(exception);

        mockMvc.perform(get("/api/hotels").param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("No existe la propiedad 'foo' para ordenar los resultados"));

        verify(service).search(any(HotelFilterRequestDto.class), any(Pageable.class));
    }

    @Test
    void search_WithStarsOutsideAllowedRange_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/hotels").param("stars", "9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Los datos enviados en la petición no son válidos"));

        verifyNoInteractions(service);
    }

    @Test
    void search_WithNonBooleanHasSuite_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/hotels").param("hasSuite", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Los datos enviados en la petición no son válidos"));

        verifyNoInteractions(service);
    }

    @Test
    void search_WithNameLongerThan50Characters_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/hotels").param("name", "a".repeat(51)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Los datos enviados en la petición no son válidos"));

        verifyNoInteractions(service);
    }

    @Test
    void findById_WhenExists_ShouldReturn200Ok() throws Exception {
        when(service.findById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/hotels/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Hotel Gran Vía"));

        verify(service).findById(1L);
    }

    @Test
    void update_WhenValidRequest_ShouldReturn200Ok() throws Exception {
        when(service.update(eq(1L), any(HotelRequestDto.class))).thenReturn(response);

        mockMvc.perform(put("/api/hotels/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Hotel Gran Vía"));

        verify(service).update(eq(1L), any(HotelRequestDto.class));
    }

    @Test
    void delete_WhenCalled_ShouldReturn204NoContent() throws Exception {
        doNothing().when(service).deleteById(1L);

        mockMvc.perform(delete("/api/hotels/{id}", 1L))
                .andExpect(status().isNoContent());

        verify(service).deleteById(1L);
    }

    @Test
    void getHotelWithReviews_WhenHotelExists_ShouldReturn200AndDetails() throws Exception {
        ReviewResponseDto review = new ReviewResponseDto("Buen servicio", 4.5);
        HotelDetailResponseDto detailResponse =
                new HotelDetailResponseDto(response, List.of(review), 4.5);
        when(service.getHotelWithReviews(1L)).thenReturn(detailResponse);

        mockMvc.perform(get("/api/hotels/{id}/details", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hotel.id").value(1))
                .andExpect(jsonPath("$.reviews[0].description").value("Buen servicio"))
                .andExpect(jsonPath("$.reviews[0].qualification").value(4.5))
                .andExpect(jsonPath("$.averageQualification").value(4.5));

        verify(service).getHotelWithReviews(1L);
    }

    @Test
    void getHotelWithReviews_WhenHotelDoesNotExist_ShouldReturn404() throws Exception {
        String errorMessage = "Hotel no encontrado con el id indicado";
        when(service.getHotelWithReviews(1L))
                .thenThrow(new EntityNotFoundException(errorMessage));

        mockMvc.perform(get("/api/hotels/{id}/details", 1L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(errorMessage));

        verify(service).getHotelWithReviews(1L);
    }
}
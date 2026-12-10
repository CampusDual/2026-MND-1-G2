package com.campusdual.cd2026mnd1g1.model.service;

import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierNeedDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderLineDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.event.StockUpdatedEvent;
import com.campusdual.cd2026mnd1g1.api.service.SupplierOrderService;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.model.entity.ProductSupplierEntity;
import com.campusdual.cd2026mnd1g1.model.entity.RoleEntity;
import com.campusdual.cd2026mnd1g1.model.entity.StockEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderLineEntity;
import com.campusdual.cd2026mnd1g1.model.entity.UserEntity;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierOrderNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.StockProductNotFoundException;
import com.campusdual.cd2026mnd1g1.model.repository.ProductSupplierRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RoleRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierOrderLineRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierOrderRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierRepository;
import com.campusdual.cd2026mnd1g1.model.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map;

@Service
@Transactional
public class SupplierOrderServiceImpl implements SupplierOrderService {
    private static final String PROVIDER_ROLE = "ROLE_PROVIDER";
    private static final Set<String> UPDATABLE_STATUSES = Set.of(
            "Pendiente", "Aceptado", "Enviado", "Cancelado");
    private static final Set<String> ACTIVE_STATUSES = Set.of("Pendiente", "Aceptado", "Enviado");
    private static final Set<String> TERMINAL_STATUSES = Set.of("Recibido", "Cancelado");

    private final SupplierRepository supplierRepository;
    private final SupplierOrderRepository orderRepository;
    private final SupplierOrderLineRepository lineRepository;
    private final StockService stockService;
    private final ProductSupplierRepository productSupplierRepository;
    private final StockRepository stockRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    public SupplierOrderServiceImpl(
            SupplierRepository supplierRepository,
            SupplierOrderRepository orderRepository,
            SupplierOrderLineRepository lineRepository,
            StockService stockService,
            ProductSupplierRepository productSupplierRepository,
            StockRepository stockRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventPublisher) {
        this.supplierRepository = supplierRepository;
        this.orderRepository = orderRepository;
        this.lineRepository = lineRepository;
        this.stockService = stockService;
        this.productSupplierRepository = productSupplierRepository;
        this.stockRepository = stockRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void provisionSupplierAccount(Long supplierId, SupplierAccountRequestDto request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().length() < 8) {
            throw new IllegalArgumentException("Se requieren credenciales válidas (contraseña de al menos 8 caracteres)");
        }
        SupplierEntity supplier = findSupplier(supplierId);
        String username = request.username().trim();
        UserEntity user = supplier.getUser();
        Long currentUserId = user == null ? null : user.getId();
        if (userRepository.findByUsername(username)
                .filter(existing -> currentUserId == null || !existing.getId().equals(currentUserId))
                .isPresent()) {
            throw new SupplierConflictException("El nombre de usuario ya está registrado");
        }
        if (user == null) {
            user = new UserEntity();
        }
        RoleEntity role = roleRepository.findByName(PROVIDER_ROLE)
                .orElseThrow(() -> new IllegalStateException("No está configurado el rol de proveedor"));
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        supplier.setUser(userRepository.save(user));
        supplierRepository.save(supplier);
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierAccountDto findSupplierAccount(Long supplierId) {
        SupplierEntity supplier = findSupplier(supplierId);
        UserEntity user = supplier.getUser();
        return new SupplierAccountDto(
                supplier.getSupplierId(),
                user == null ? null : user.getUsername(),
                user != null);
    }

    @Override
    public SupplierOrderDto createOrder(SupplierOrderCreateRequestDto request) {
        if (request == null || request.supplierId() == null || request.lines() == null
                || request.lines().isEmpty()) {
            throw new IllegalArgumentException("La orden requiere proveedor y al menos una línea");
        }
        SupplierEntity supplier = findSupplier(request.supplierId());
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new SupplierConflictException("No se pueden crear órdenes para un proveedor inactivo");
        }
        Set<Long> productIds = new HashSet<>();
        for (var line : request.lines()) {
            if (line == null || line.productId() == null || line.productId() <= 0
                    || line.quantity() == null || line.quantity() <= 0) {
                throw new IllegalArgumentException("Cada línea requiere un producto y una cantidad entera positiva");
            }
            if (!productIds.add(line.productId())) {
                throw new SupplierConflictException("No se puede repetir un producto en la misma orden");
            }
            ProductSupplierEntity link = productSupplierRepository
                    .findByProductProductIdAndSupplierSupplierId(line.productId(), supplier.getSupplierId())
                    .filter(row -> Boolean.TRUE.equals(row.getActive()))
                    .orElseThrow(() -> new SupplierConflictException(
                            "Todos los productos deben estar vinculados al proveedor seleccionado"));
            if (!Boolean.TRUE.equals(link.getProduct().getActive())) {
                throw new SupplierConflictException("No se pueden ordenar productos inactivos");
            }
            if (link.getProduct().getUds() >= link.getProduct().getMinimumStock()) {
                throw new SupplierConflictException(
                        "Solo se pueden solicitar productos cuyo stock esté por debajo del mínimo");
            }
        }

        SupplierOrderEntity order = new SupplierOrderEntity();
        order.setSupplier(supplier);
        order.setStatus("Pendiente");
        order.setCreationDate(LocalDateTime.now());
        for (var requestedLine : request.lines()) {
            StockEntity product = stockRepository.findById(requestedLine.productId())
                    .orElseThrow(() -> new StockProductNotFoundException(requestedLine.productId()));
            SupplierOrderLineEntity line = new SupplierOrderLineEntity();
            line.setSupplierOrder(order);
            line.setSupplier(supplier);
            line.setProduct(product);
            line.setQuantity(requestedLine.quantity());
            order.getLines().add(line);
        }
        SupplierOrderEntity savedOrder = orderRepository.saveAndFlush(order);
        publishOrderInventoryUpdates(savedOrder);
        return mapOrder(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierOrderDto> findAllOrders() {
        return orderRepository.findAllByOrderByCreationDateDescOrderIdDesc().stream()
                .map(this::mapOrder).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierOrderDto> findProviderOrders(String username) {
        SupplierEntity supplier = supplierRepository.findByUserUsername(username)
                .orElseThrow(() -> new SupplierNotFoundException(
                        "La cuenta autenticada no está vinculada a un proveedor"));
        return orderRepository.findAllBySupplierSupplierIdOrderByCreationDateDescOrderIdDesc(
                        supplier.getSupplierId()).stream()
                .map(this::mapOrder).toList();
    }

    @Override
    public SupplierOrderDto updateProviderOrder(
            Long orderId, String username, SupplierOrderUpdateRequestDto request) {
        SupplierEntity supplier = supplierRepository.findByUserUsername(username)
                .orElseThrow(() -> new SupplierNotFoundException(
                        "La cuenta autenticada no está vinculada a un proveedor"));
        SupplierOrderEntity order = findOrderForUpdate(orderId);
        if (!order.getSupplier().getSupplierId().equals(supplier.getSupplierId())) {
            throw new SupplierOrderNotFoundException(orderId);
        }
        return applyUpdate(order, request);
    }

    @Override
    public SupplierOrderDto updateOrder(Long orderId, SupplierOrderUpdateRequestDto request) {
        return applyUpdate(findOrderForUpdate(orderId), request);
    }

    @Override
    public SupplierOrderDto receiveOrder(Long orderId, String actorUsername) {
        if (actorUsername == null || actorUsername.isBlank()) {
            throw new IllegalArgumentException("El usuario que confirma la recepción no es válido");
        }
        SupplierOrderEntity order = findOrderForUpdate(orderId);
        if (!ACTIVE_STATUSES.contains(order.getStatus())) {
            throw new SupplierConflictException("No se puede recibir una orden recibida o cancelada");
        }

        Map<Long, Integer> quantitiesByProduct = new TreeMap<>();
        for (SupplierOrderLineEntity line : order.getLines()) {
            try {
                quantitiesByProduct.merge(
                        line.getProduct().getProductId(), line.getQuantity(), Math::addExact);
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException(
                        "La cantidad total de una línea del pedido supera el límite permitido", exception);
            }
        }
        if (quantitiesByProduct.isEmpty()) {
            throw new SupplierConflictException("No se puede recibir un pedido sin líneas");
        }
        for (Map.Entry<Long, Integer> productQuantity : quantitiesByProduct.entrySet()) {
            stockService.recordSupplierOrderReceipt(
                    order.getOrderId(), productQuantity.getKey(), productQuantity.getValue(), actorUsername);
        }
        order.setStatus("Recibido");
        order.setReceivedAt(LocalDateTime.now());
        return mapOrder(orderRepository.saveAndFlush(order));
    }

    @Override
    public SupplierOrderDto undoReceipt(Long orderId, String actorUsername) {
        if (actorUsername == null || actorUsername.isBlank()) {
            throw new IllegalArgumentException("El usuario que deshace la recepción no es válido");
        }
        SupplierOrderEntity order = findOrderForUpdate(orderId);
        if (!"Recibido".equals(order.getStatus()) || order.getReceivedAt() == null) {
            throw new SupplierConflictException("El pedido no tiene una recepción activa que se pueda deshacer");
        }

        Map<Long, Integer> quantitiesByProduct = new TreeMap<>();
        for (SupplierOrderLineEntity line : order.getLines()) {
            try {
                quantitiesByProduct.merge(
                        line.getProduct().getProductId(), line.getQuantity(), Math::addExact);
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException(
                        "La cantidad total de una línea del pedido supera el límite permitido", exception);
            }
        }
        if (quantitiesByProduct.isEmpty()) {
            throw new SupplierConflictException("No se puede deshacer la recepción de un pedido sin líneas");
        }
        for (Map.Entry<Long, Integer> productQuantity : quantitiesByProduct.entrySet()) {
            stockService.reverseSupplierOrderReceipt(
                    order.getOrderId(), productQuantity.getKey(), productQuantity.getValue(), actorUsername);
        }
        order.setStatus("Pendiente");
        order.setReceivedAt(null);
        SupplierOrderDto updatedOrder = mapOrder(orderRepository.saveAndFlush(order));
        return updatedOrder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierNeedDto> findNeeds() {
        return stockRepository.findAll().stream()
                .filter(product -> Boolean.TRUE.equals(product.getActive()))
                .filter(product -> product.getUds() < product.getMinimumStock())
                .map(product -> {
                    boolean alreadyOrdered = lineRepository.existsInActiveOrder(
                            product.getProductId(), TERMINAL_STATUSES);
                    List<SupplierNeedDto.SupplierOptionDto> options = productSupplierRepository
                            .findAllByProductProductIdAndActiveTrueOrderBySupplierNameAsc(product.getProductId())
                            .stream()
                            .filter(link -> Boolean.TRUE.equals(link.getSupplier().getActive()))
                            .map(this::mapOption)
                            .toList();
                    return new SupplierNeedDto(product.getProductId(), product.getName(), product.getUds(),
                            product.getMinimumStock(), product.getMinimumStock() - product.getUds(),
                            alreadyOrdered, options);
                }).toList();
    }

    private SupplierOrderDto applyUpdate(SupplierOrderEntity order, SupplierOrderUpdateRequestDto request) {
        if (request == null || !UPDATABLE_STATUSES.contains(request.status())) {
            throw new IllegalArgumentException("El estado de la orden no es válido");
        }
        if (TERMINAL_STATUSES.contains(order.getStatus())) {
            throw new SupplierConflictException("No se puede modificar una orden recibida o cancelada");
        }
        if (request.deliveryDate() != null
                && request.deliveryDate().isBefore(order.getCreationDate().toLocalDate())) {
            throw new IllegalArgumentException("La fecha de entrega no puede ser anterior a la creación");
        }
        String previousStatus = order.getStatus();
        order.setStatus(request.status());
        order.setDeliveryDate(request.deliveryDate());
        SupplierOrderEntity updatedOrder = orderRepository.save(order);
        if (!previousStatus.equals(updatedOrder.getStatus())) {
            publishOrderInventoryUpdates(updatedOrder);
        }
        return mapOrder(updatedOrder);
    }

    private void publishOrderInventoryUpdates(SupplierOrderEntity order) {
        order.getLines().stream()
                .map(line -> line.getProduct().getProductId())
                .distinct()
                .forEach(productId -> eventPublisher.publishEvent(new StockUpdatedEvent(productId)));
    }

    private SupplierEntity findSupplier(Long supplierId) {
        if (supplierId == null || supplierId <= 0) {
            throw new IllegalArgumentException("El id del proveedor debe ser mayor que cero");
        }
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new SupplierNotFoundException(supplierId));
    }

    private SupplierOrderEntity findOrderForUpdate(Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw new IllegalArgumentException("El id de la orden debe ser mayor que cero");
        }
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new SupplierOrderNotFoundException(orderId));
    }

    private SupplierNeedDto.SupplierOptionDto mapOption(ProductSupplierEntity link) {
        return new SupplierNeedDto.SupplierOptionDto(
                link.getSupplier().getSupplierId(), link.getSupplier().getName());
    }

    private SupplierOrderDto mapOrder(SupplierOrderEntity order) {
        List<SupplierOrderLineDto> lines = order.getLines().stream()
                .map(line -> new SupplierOrderLineDto(
                        line.getProduct().getProductId(), line.getProduct().getName(), line.getQuantity()))
                .toList();
        return new SupplierOrderDto(order.getOrderId(), order.getSupplier().getSupplierId(),
                order.getSupplier().getName(), order.getStatus(), order.getCreationDate(),
                order.getDeliveryDate(), order.getReceivedAt(), lines);
    }
}

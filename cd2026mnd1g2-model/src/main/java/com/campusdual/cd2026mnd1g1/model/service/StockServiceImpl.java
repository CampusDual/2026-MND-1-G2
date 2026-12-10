package com.campusdual.cd2026mnd1g1.model.service;

import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.LaundryMoveDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockSummaryDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.event.StockUpdatedEvent;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.model.entity.RequestSubcategoryEntity;
import com.campusdual.cd2026mnd1g1.model.entity.ServiceRequestEntity;
import com.campusdual.cd2026mnd1g1.model.entity.StockEntity;
import com.campusdual.cd2026mnd1g1.model.entity.StockMovementEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderLineEntity;
import com.campusdual.cd2026mnd1g1.model.entity.WorkerEntity;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.ServiceRequestNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.StockInsufficientException;
import com.campusdual.cd2026mnd1g1.model.exception.StockProductNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierOrderNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.WorkerNotFoundException;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.ServiceRequestRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockMovementRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierOrderLineRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierOrderRepository;
import com.campusdual.cd2026mnd1g1.model.repository.WorkerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;

@Service
@Transactional
public class StockServiceImpl implements StockService {
    private static final String CONSUMABLE = "CONSUMABLE";
    private static final String REUSABLE = "REUSABLE";
    private static final String STOCK_ENTRY = "STOCK_ENTRY";
    private static final String CONSUMPTION = "CONSUMPTION";
    private static final String TO_LAUNDRY = "TO_LAUNDRY";
    private static final String FROM_LAUNDRY = "FROM_LAUNDRY";
    private static final String DISPOSAL = "DISPOSAL";
    private static final String WAREHOUSE = "WAREHOUSE";
    private static final String LAUNDRY = "LAUNDRY";
    private static final String CORRECT = "CORRECT";
    private static final String REORDER = "REORDER";
    private static final String ORDERED = "ORDERED";
    private static final String ORDER_RECEIPT = "ORDER_RECEIPT";
    private static final String ORDER_RECEIPT_REVERSAL = "ORDER_RECEIPT_REVERSAL";
    private static final Set<String> ACTIVE_ORDER_STATUSES = Set.of("Pendiente", "Aceptado", "Enviado");

    private final StockRepository stockRepository;
    private final StockMovementRepository movementRepository;
    private final SupplierOrderLineRepository supplierOrderLineRepository;
    private final SupplierOrderRepository supplierOrderRepository;
    private final RequestSubcategoryRepository subcategoryRepository;
    private final WorkerRepository workerRepository;
    private final ServiceRequestRepository requestRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StockServiceImpl(
            StockRepository stockRepository,
            StockMovementRepository movementRepository,
            SupplierOrderLineRepository supplierOrderLineRepository,
            SupplierOrderRepository supplierOrderRepository,
            RequestSubcategoryRepository subcategoryRepository,
            WorkerRepository workerRepository,
            ServiceRequestRepository requestRepository,
            ApplicationEventPublisher eventPublisher) {
        this.stockRepository = stockRepository;
        this.movementRepository = movementRepository;
        this.supplierOrderLineRepository = supplierOrderLineRepository;
        this.supplierOrderRepository = supplierOrderRepository;
        this.subcategoryRepository = subcategoryRepository;
        this.workerRepository = workerRepository;
        this.requestRepository = requestRepository;
        this.eventPublisher = eventPublisher;
    }

    private void requireConsumable(StockEntity product) {
        if (!CONSUMABLE.equals(product.getStockType())) {
            throw new RequestConflictException("Esta operación solo está disponible para productos consumibles");
        }
    }

    /** Devuelve el inventario activo y sus contadores calculados desde las cantidades actuales. */
    @Override
    @Transactional(readOnly = true)
    public StockSummaryDto findStock() {
        Map<Long, Integer> pendingUnitsByProduct = supplierOrderLineRepository
                .findPendingUnitsByProduct(ACTIVE_ORDER_STATUSES).stream()
                .collect(Collectors.toMap(
                        SupplierOrderLineRepository.PendingOrderUnitsProjection::getProductId,
                        row -> Math.toIntExact(row.getPendingUnits())));
        List<StockProductDto> products = stockRepository.findAllByActiveTrueOrderByNameAsc().stream()
                .map(product -> mapProduct(product,
                        pendingUnitsByProduct.getOrDefault(product.getProductId(), 0)))
                .toList();
        long correct = products.stream().filter(product -> CORRECT.equals(product.status())).count();
        long reorder = products.stream().filter(product -> REORDER.equals(product.status())).count();
        long ordered = products.stream().filter(product -> ORDERED.equals(product.status())).count();
        return new StockSummaryDto(products, (long) products.size(), correct, reorder, ordered);
    }

    @Override
    public StockProductDto moveLaundry(LaundryMoveDto request, String actorUsername) {
        validateActor(actorUsername);
        workerRepository.findByUserUsername(actorUsername).ifPresent(worker -> {
            if (!Boolean.TRUE.equals(worker.getUser().getEnabled())) {
                throw new RequestConflictException("El trabajador está desactivado");
            }
        });
        if (request == null || request.productId() == null
                || request.quantity() == null || request.quantity() <= 0) {
            throw new IllegalArgumentException("Datos de movimiento de lavandería incompletos");
        }
        String key = requiredKey(request.idempotencyKey());
        StockMovementEntity previous = movementRepository.findByIdempotencyKey(key).orElse(null);
        if (previous != null) {
            return mapProduct(previous.getProduct());
        }
        StockEntity product = findProductForUpdate(request.productId());
        requireReusable(product);
        int quantity = request.quantity();
        int fromPending = product.getLaundryPendingUnits();
        int fromWashing = product.getLaundryWashingUnits();
        int fromClean = product.getLaundryCleanUnits();
        int warehouse = product.getWarehouseUnits();
        int laundry = product.getLaundryUnits();
        String movementType;
        if ("PENDING".equals(request.fromState()) && "WASHING".equals(request.toState())) {
            requireAvailable(product, fromPending, quantity);
            product.setLaundryPendingUnits(fromPending - quantity);
            product.setLaundryWashingUnits(fromWashing + quantity);
            movementType = "LAUNDRY_PENDING_TO_WASHING";
        } else if ("WASHING".equals(request.fromState()) && "CLEAN".equals(request.toState())) {
            requireAvailable(product, fromWashing, quantity);
            requireCompleteLaundryBatch(fromWashing, quantity);
            product.setLaundryWashingUnits(fromWashing - quantity);
            product.setLaundryCleanUnits(fromClean + quantity);
            movementType = "LAUNDRY_WASHING_TO_CLEAN";
        } else if ("CLEAN".equals(request.fromState()) && "WAREHOUSE".equals(request.toState())) {
            requireAvailable(product, fromClean, quantity);
            requireCompleteLaundryBatch(fromClean, quantity);
            requireAvailable(product, laundry, quantity);
            product.setLaundryCleanUnits(fromClean - quantity);
            product.setLaundryUnits(laundry - quantity);
            product.setWarehouseUnits(warehouse + quantity);
            movementType = "LAUNDRY_CLEAN_TO_WAREHOUSE";
        } else {
            throw new IllegalArgumentException("Transición de lavandería no permitida");
        }
        stockRepository.save(product);
        saveMovement(product, movementType, quantity, LAUNDRY, request.reason(),
                actorUsername, findWorker(actorUsername), null, key,
                warehouse, laundry, product.getUds(),
                product.getWarehouseUnits(), product.getLaundryUnits(), product.getUds());
        publishStockUpdate(product.getProductId());
        return mapProduct(product);
    }

    private void requireCompleteLaundryBatch(int available, int requested) {
        if (available != requested) {
            throw new RequestConflictException(
                    "Las unidades en lavado o finalizadas deben moverse completas");
        }
    }

    /** Crea un producto y registra su inventario inicial como un movimiento de entrada. */
    @Override
    public StockProductDto createProduct(StockCreateRequestDto request, String actorUsername) {
        validateActor(actorUsername);
        if (request == null) {
            throw new IllegalArgumentException("Los datos del producto son obligatorios");
        }
        String name = requiredText(request.name(), "El nombre del producto es obligatorio");
        String type = normalizeProductType(request.stockType());
        int initialUnits = requireNonNegative(request.initialUnits(), "El stock inicial no puede ser negativo");
        int minimumStock = requireNonNegative(request.minimumStock(), "El stock mínimo no puede ser negativo");
        String creationKey = requiredKey(request.idempotencyKey());

        StockEntity priorProduct = stockRepository.findByCreationKey(creationKey).orElse(null);
        if (priorProduct != null) {
            if (!priorProduct.getName().equalsIgnoreCase(name)
                    || !priorProduct.getStockType().equals(type)) {
                throw new RequestConflictException("La clave de creación ya se utilizó para otro producto");
            }
            return mapProduct(priorProduct);
        }
        if (stockRepository.existsByNameIgnoreCase(name)) {
            throw new RequestConflictException("Ya existe un producto con ese nombre");
        }

        StockEntity product = new StockEntity();
        product.setName(name);
        product.setNormalizedName(normalizeName(name));
        product.setDescription(normalizeDescription(request.description()));
        product.setStockType(type);
        product.setMinimumStock(minimumStock);
        product.setUds(initialUnits);
        product.setWarehouseUnits(initialUnits);
        product.setLaundryUnits(0);
        product.setActive(true);
        product.setCreationKey(creationKey);
        Set<Long> associationIds = new LinkedHashSet<>();
        if (request.subcategoryIds() != null) {
            associationIds.addAll(request.subcategoryIds());
        }
        if (request.subcategoryId() != null) {
            associationIds.add(request.subcategoryId());
        }
        Set<RequestSubcategoryEntity> associations = new LinkedHashSet<>();
        for (Long subcategoryId : associationIds) {
            validateSubcategory(subcategoryId);
            RequestSubcategoryEntity subcategory = subcategoryRepository.findById(subcategoryId)
                    .orElseThrow(() -> new IllegalArgumentException("La subcategoría no existe"));
            associations.add(subcategory);
        }
        if (!associations.isEmpty()) {
            product.setSubcategory(associations.iterator().next());
        }
        product.setSubcategories(associations);
        product = stockRepository.saveAndFlush(product);

        if (initialUnits > 0) {
            saveMovement(product, STOCK_ENTRY, initialUnits, null, null, actorUsername,
                    findWorker(actorUsername), null, creationKey,
                    0, 0, 0, initialUnits, 0, initialUnits);
        }
        publishStockUpdate(product.getProductId());
        return mapProduct(product);
    }

    /** Actualiza datos descriptivos y el mínimo sin alterar cantidades ni tipo de producto. */
    @Override
    public StockProductDto updateProduct(Long productId, StockUpdateRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos de edición son obligatorios");
        }
        StockEntity product = findProductForUpdate(productId);
        String name = requiredText(request.name(), "El nombre del producto es obligatorio");
        int minimumStock = requireNonNegative(request.minimumStock(), "El stock mínimo no puede ser negativo");
        if (stockRepository.existsByNameIgnoreCaseAndProductIdNot(name, productId)) {
            throw new RequestConflictException("Ya existe un producto con ese nombre");
        }
        product.setName(name);
        product.setNormalizedName(normalizeName(name));
        product.setDescription(normalizeDescription(request.description()));
        product.setMinimumStock(minimumStock);
        if (request.subcategoryIds() != null) {
            Set<RequestSubcategoryEntity> associations = new LinkedHashSet<>();
            for (Long subcategoryId : request.subcategoryIds()) {
                validateSubcategory(subcategoryId);
                associations.add(subcategoryRepository.findById(subcategoryId)
                        .orElseThrow(() -> new IllegalArgumentException("La subcategoría no existe")));
            }
            product.setSubcategories(associations);
            product.setSubcategory(associations.isEmpty() ? null : associations.iterator().next());
        }
        StockEntity updatedProduct = stockRepository.save(product);
        publishStockUpdate(updatedProduct.getProductId());
        return mapProduct(updatedProduct);
    }

    /** Consulta los movimientos históricos de un producto, incluidos los productos desactivados. */
    @Override
    @Transactional(readOnly = true)
    public List<StockMovementDto> findMovements(Long productId) {
        if (!stockRepository.existsById(productId)) {
            throw new StockProductNotFoundException(productId);
        }
        return movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(productId)
                .stream().map(this::mapMovement).toList();
    }

    /** Aplica un movimiento con bloqueo de inventario y clave de idempotencia. */
    @Override
    public StockMovementDto createMovement(
            Long productId,
            StockMovementCreateRequestDto request,
            String actorUsername,
            Long workerId) {
        validateActor(actorUsername);
        validateMovementRequest(request);
        StockMovementEntity previousAttempt = movementRepository
                .findByIdempotencyKey(request.idempotencyKey()).orElse(null);
        if (previousAttempt != null) {
            validateDuplicateAttempt(previousAttempt, productId, request);
            return mapMovement(previousAttempt);
        }

        WorkerEntity worker = workerId == null ? findWorker(actorUsername) : findWorker(workerId);
        ServiceRequestEntity serviceRequest = null;
        if (request.serviceRequestId() != null) {
            serviceRequest = validateWorkerTask(request.serviceRequestId(), worker);
        }
        StockEntity product = findProductForUpdate(productId);
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new RequestConflictException("El producto está desactivado");
        }
        previousAttempt = movementRepository.findByIdempotencyKey(request.idempotencyKey()).orElse(null);
        if (previousAttempt != null) {
            validateDuplicateAttempt(previousAttempt, productId, request);
            return mapMovement(previousAttempt);
        }
        validateTaskFulfillmentMovement(serviceRequest, product, request);

        int previousWarehouse = product.getWarehouseUnits();
        int previousLaundry = product.getLaundryUnits();
        int previousTotal = product.getUds();
        int quantity = request.quantity();
        int nextWarehouse = previousWarehouse;
        int nextLaundry = previousLaundry;
        int nextTotal = previousTotal;
        String type = request.movementType();

        switch (type) {
            case STOCK_ENTRY -> {
                nextWarehouse = addUnits(previousWarehouse, quantity);
                nextTotal = addUnits(previousTotal, quantity);
            }
            case CONSUMPTION -> {
                requireConsumable(product);
                requireAvailable(product, previousWarehouse, quantity);
                nextWarehouse -= quantity;
                nextTotal -= quantity;
            }
            case TO_LAUNDRY -> {
                requireReusable(product);
                requireAvailable(product, previousWarehouse, quantity);
                nextWarehouse -= quantity;
                nextLaundry = addUnits(previousLaundry, quantity);
                product.setLaundryPendingUnits(
                        (product.getLaundryPendingUnits() == null ? 0 : product.getLaundryPendingUnits()) + quantity);
            }
            case FROM_LAUNDRY -> {
                requireReusable(product);
                requireAvailable(product, previousLaundry, quantity);
                requireAvailable(product,
                        product.getLaundryCleanUnits() == null ? 0 : product.getLaundryCleanUnits(),
                        quantity);
                nextLaundry -= quantity;
                nextWarehouse = addUnits(previousWarehouse, quantity);
                product.setLaundryCleanUnits(product.getLaundryCleanUnits() - quantity);
            }
            case DISPOSAL -> {
                if (WAREHOUSE.equals(request.sourceState())) {
                    requireAvailable(product, previousWarehouse, quantity);
                    nextWarehouse -= quantity;
                } else if (REUSABLE.equals(product.getStockType())) {
                    requireAvailable(product, previousLaundry, quantity);
                    nextLaundry -= quantity;
                } else {
                    throw new RequestConflictException(
                            "Los productos consumibles solo pueden desecharse desde el almacén");
                }
                nextTotal -= quantity;
            }
            case "DELIVERY_TO_CABIN" -> {
                requireReusable(product);
                requireAvailable(product, previousWarehouse, quantity);
                nextWarehouse -= quantity;
                nextTotal -= quantity;
                product.setInUseUnits(addUnits(
                        product.getInUseUnits() == null ? 0 : product.getInUseUnits(), quantity));
            }
            case "COLLECTION_TO_LAUNDRY" -> {
                requireReusable(product);
                requireAvailable(product,
                        product.getInUseUnits() == null ? 0 : product.getInUseUnits(), quantity);
                product.setInUseUnits(
                        (product.getInUseUnits() == null ? 0 : product.getInUseUnits()) - quantity);
                nextLaundry = addUnits(previousLaundry, quantity);
                nextTotal = addUnits(previousTotal, quantity);
                product.setLaundryPendingUnits(
                        (product.getLaundryPendingUnits() == null ? 0 : product.getLaundryPendingUnits()) + quantity);
            }
            case "COLLECTION_TO_DISPOSAL" -> {
                requireReusable(product);
                requireAvailable(product,
                        product.getInUseUnits() == null ? 0 : product.getInUseUnits(), quantity);
                product.setInUseUnits(
                        (product.getInUseUnits() == null ? 0 : product.getInUseUnits()) - quantity);
            }
            default -> throw new IllegalArgumentException("Tipo de movimiento no permitido");
        }

        product.setWarehouseUnits(nextWarehouse);
        product.setLaundryUnits(nextLaundry);
        product.setUds(nextTotal);
        stockRepository.save(product);
        StockMovementEntity movement = saveMovement(product, type, quantity,
                request.sourceState(), request.reason(), actorUsername, worker, serviceRequest,
                request.idempotencyKey(), previousWarehouse, previousLaundry, previousTotal,
                nextWarehouse, nextLaundry, nextTotal);
        publishStockUpdate(product.getProductId());
        return mapMovement(movement);
    }

    @Override
    public StockMovementDto recordSupplierOrderReceipt(
            Long orderId,
            Long productId,
            Integer quantity,
            String actorUsername) {
        validateActor(actorUsername);
        if (orderId == null || orderId <= 0 || productId == null || productId <= 0
                || quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Los datos de recepción del pedido no son válidos");
        }
        SupplierOrderEntity order = supplierOrderRepository.findById(orderId)
                .orElseThrow(() -> new SupplierOrderNotFoundException(orderId));
        if (!ACTIVE_ORDER_STATUSES.contains(order.getStatus())) {
            throw new SupplierConflictException("El pedido ya no admite entradas de stock");
        }
        int orderedQuantity = 0;
        try {
            for (SupplierOrderLineEntity line : order.getLines()) {
                if (line.getProduct().getProductId().equals(productId)) {
                    orderedQuantity = Math.addExact(orderedQuantity, line.getQuantity());
                }
            }
        } catch (ArithmeticException exception) {
            throw new SupplierConflictException("La cantidad total del pedido supera el límite permitido");
        }
        if (orderedQuantity != quantity) {
            throw new SupplierConflictException("La cantidad recibida no coincide con las líneas del pedido");
        }
        StockEntity product = findProductForUpdate(productId);
        int previousWarehouse = product.getWarehouseUnits();
        int previousLaundry = product.getLaundryUnits();
        int previousTotal = product.getUds();
        int nextWarehouse = addUnits(previousWarehouse, quantity);
        int nextTotal = addUnits(previousTotal, quantity);
        product.setWarehouseUnits(nextWarehouse);
        product.setUds(nextTotal);
        stockRepository.save(product);

        StockMovementEntity movement = saveMovement(
                product, ORDER_RECEIPT, quantity, null, "Recepción del pedido #" + orderId,
                actorUsername, null, null, order, newOrderMovementKey(orderId, productId),
                previousWarehouse, previousLaundry, previousTotal,
                nextWarehouse, previousLaundry, nextTotal);
        publishStockUpdate(productId);
        return mapMovement(movement);
    }

    @Override
    public StockMovementDto reverseSupplierOrderReceipt(
            Long orderId,
            Long productId,
            Integer quantity,
            String actorUsername) {
        validateActor(actorUsername);
        if (orderId == null || orderId <= 0 || productId == null || productId <= 0
                || quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Los datos de reversión de recepción no son válidos");
        }
        SupplierOrderEntity order = supplierOrderRepository.findById(orderId)
                .orElseThrow(() -> new SupplierOrderNotFoundException(orderId));
        if (!"Recibido".equals(order.getStatus()) || order.getReceivedAt() == null) {
            throw new SupplierConflictException("El pedido no tiene una recepción activa que se pueda deshacer");
        }
        int orderedQuantity = 0;
        try {
            for (SupplierOrderLineEntity line : order.getLines()) {
                if (line.getProduct().getProductId().equals(productId)) {
                    orderedQuantity = Math.addExact(orderedQuantity, line.getQuantity());
                }
            }
        } catch (ArithmeticException exception) {
            throw new SupplierConflictException("La cantidad total del pedido supera el límite permitido");
        }
        if (orderedQuantity != quantity) {
            throw new SupplierConflictException("La cantidad a revertir no coincide con las líneas del pedido");
        }

        StockEntity product = findProductForUpdate(productId);
        int previousWarehouse = product.getWarehouseUnits();
        int previousLaundry = product.getLaundryUnits();
        int previousTotal = product.getUds();
        if (previousWarehouse < quantity || previousTotal < quantity) {
            throw new SupplierConflictException(
                    "No se puede deshacer la recepción porque las unidades ya no están disponibles en almacén");
        }
        int nextWarehouse = previousWarehouse - quantity;
        int nextTotal = previousTotal - quantity;
        product.setWarehouseUnits(nextWarehouse);
        product.setUds(nextTotal);
        stockRepository.save(product);

        StockMovementEntity movement = saveMovement(
                product, ORDER_RECEIPT_REVERSAL, quantity, WAREHOUSE,
                "Reversión de recepción del pedido #" + orderId,
                actorUsername, null, null, order, newOrderMovementKey(orderId, productId),
                previousWarehouse, previousLaundry, previousTotal,
                nextWarehouse, previousLaundry, nextTotal);
        publishStockUpdate(productId);
        return mapMovement(movement);
    }

    private String newOrderMovementKey(Long orderId, Long productId) {
        return "supplier-order:" + orderId + ":" + productId + ":" + UUID.randomUUID();
    }

    /** Descuenta una entrega consumible al resolver la solicitud, dentro de su transacción. */
    @Override
    public void recordRequestConsumption(
            Long subcategoryId,
            Integer quantity,
            Long serviceRequestId,
            String actorUsername,
            Long workerId) {
        if (quantity == null || quantity < 1) {
            return;
        }
        validateActor(actorUsername);
        List<StockEntity> eligibleProducts = stockRepository
                .findAllBySubcategorySubcategoryIdForUpdate(subcategoryId).stream()
                .filter(product -> Boolean.TRUE.equals(product.getActive()))
                .filter(product -> CONSUMABLE.equals(product.getStockType()))
                .toList();
        if (eligibleProducts.isEmpty()) {
            return;
        }
        long explicitlyProcessed = eligibleProducts.stream()
                .mapToLong(product -> findTaskFulfillmentQuantity(serviceRequestId, product.getProductId()))
                .sum();
        if (explicitlyProcessed > 0) {
            if (explicitlyProcessed != quantity) {
                throw new RequestConflictException(
                        "Registra el consumo y desecho de todas las unidades antes de finalizar la solicitud");
            }
            return;
        }
        if (eligibleProducts.size() > 1) {
            throw new RequestConflictException(
                    "Hay varios productos consumibles asociados a esta subcategoría; registra el movimiento del producto correspondiente antes de finalizar la solicitud");
        }
        StockEntity product = eligibleProducts.getFirst();
        int available = product.getUds();
        if (available < quantity) {
            throw new StockInsufficientException(product.getName(), available, quantity);
        }
        int next = available - quantity;
        product.setUds(next);
        product.setWarehouseUnits(next);
        stockRepository.save(product);
        saveMovement(product, CONSUMPTION, quantity, null, null, actorUsername,
                findWorker(workerId), requestRepository.getReferenceById(serviceRequestId),
                "request-consumption-" + serviceRequestId,
                available, 0, available, next, 0, next);
        publishStockUpdate(product.getProductId());
    }

    /** Verifica que una subcategoría exista y pertenezca a una categoría de servicio. */
    @Override
    public void validateSubcategory(Long subcategoryId) {
        if (subcategoryId == null || subcategoryId <= 0) {
            throw new IllegalArgumentException("La subcategoría no es válida");
        }
        RequestSubcategoryEntity subcategory = subcategoryRepository.findById(subcategoryId)
                .orElseThrow(() -> new IllegalArgumentException("La subcategoría no existe"));
        if (!"SERVICE".equals(subcategory.getCategory().getType())) {
            throw new IllegalArgumentException(
                    "Solo se pueden vincular productos con subcategorías de tipo SERVICE");
        }
    }

    private String normalizeDepartment(String department) {
        return "MANTENIMIENTO".equals(department) ? "MANTENIMIENTO" : "HOUSEKEEPING";
    }

    private StockEntity findProductForUpdate(Long productId) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("El identificador del producto no es válido");
        }
        return stockRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new StockProductNotFoundException(productId));
    }

    private StockProductDto mapProduct(StockEntity product) {
        int pendingOrderUnits = Math.toIntExact(supplierOrderLineRepository
                .sumPendingUnitsByProduct(product.getProductId(), ACTIVE_ORDER_STATUSES));
        return mapProduct(product, pendingOrderUnits);
    }

    private StockProductDto mapProduct(StockEntity product, int pendingOrderUnits) {
        String status = stockStatus(product, pendingOrderUnits);
        RequestSubcategoryEntity subcategory = product.getSubcategory();
        Set<Long> subcategoryIds = product.getSubcategories().stream()
                .map(RequestSubcategoryEntity::getSubcategoryId)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        return new StockProductDto(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getStockType(),
                product.getUds(),
                pendingOrderUnits,
                product.getWarehouseUnits(),
                product.getLaundryUnits(),
                product.getMinimumStock(),
                status,
                subcategory == null ? null : subcategory.getSubcategoryId(),
                subcategory == null ? null : subcategory.getName(),
                subcategoryIds,
                product.getLaundryPendingUnits(),
                product.getLaundryWashingUnits(),
                product.getLaundryCleanUnits(),
                product.getInUseUnits(),
                product.getActive());
    }

    private String stockStatus(StockEntity product, int pendingOrderUnits) {
        int available = REUSABLE.equals(product.getStockType())
                ? product.getWarehouseUnits() : product.getUds();
        int minimum = product.getMinimumStock();
        if (pendingOrderUnits > 0) {
            return ORDERED;
        }
        if (available < minimum) {
            return REORDER;
        }
        return CORRECT;
    }

    private StockMovementDto mapMovement(StockMovementEntity movement) {
        WorkerEntity worker = movement.getWorker();
        ServiceRequestEntity request = movement.getServiceRequest();
        return new StockMovementDto(
                movement.getMovementId(),
                movement.getProduct().getProductId(),
                movement.getProduct().getName(),
                movement.getMovementType(),
                movement.getQuantity(),
                movement.getSourceState(),
                movement.getReason(),
                movement.getCreatedAt(),
                movement.getActorUsername(),
                worker == null ? null : worker.getWorkerId(),
                request == null ? null : request.getServiceRequestId(),
                movement.getSupplierOrder() == null ? null : movement.getSupplierOrder().getOrderId(),
                movement.getPreviousWarehouse(),
                movement.getPreviousLaundry(),
                movement.getPreviousTotal(),
                movement.getNextWarehouse(),
                movement.getNextLaundry(),
                movement.getNextTotal());
    }

    private StockMovementEntity saveMovement(
            StockEntity product,
            String type,
            int quantity,
            String sourceState,
            String reason,
            String actorUsername,
            WorkerEntity worker,
            ServiceRequestEntity request,
            String idempotencyKey,
            int previousWarehouse,
            int previousLaundry,
            int previousTotal,
            int nextWarehouse,
            int nextLaundry,
            int nextTotal) {
        return saveMovement(product, type, quantity, sourceState, reason, actorUsername, worker, request,
                null, idempotencyKey, previousWarehouse, previousLaundry, previousTotal,
                nextWarehouse, nextLaundry, nextTotal);
    }

    private StockMovementEntity saveMovement(
            StockEntity product,
            String type,
            int quantity,
            String sourceState,
            String reason,
            String actorUsername,
            WorkerEntity worker,
            ServiceRequestEntity request,
            SupplierOrderEntity supplierOrder,
            String idempotencyKey,
            int previousWarehouse,
            int previousLaundry,
            int previousTotal,
            int nextWarehouse,
            int nextLaundry,
            int nextTotal) {
        StockMovementEntity movement = new StockMovementEntity();
        movement.setProduct(product);
        movement.setMovementType(type);
        movement.setQuantity(quantity);
        movement.setSourceState(sourceState);
        movement.setReason(reason);
        movement.setCreatedAt(LocalDateTime.now());
        movement.setActorUsername(actorUsername);
        movement.setWorker(worker);
        movement.setServiceRequest(request);
        movement.setSupplierOrder(supplierOrder);
        movement.setIdempotencyKey(idempotencyKey);
        movement.setPreviousWarehouse(previousWarehouse);
        movement.setPreviousLaundry(previousLaundry);
        movement.setPreviousTotal(previousTotal);
        movement.setNextWarehouse(nextWarehouse);
        movement.setNextLaundry(nextLaundry);
        movement.setNextTotal(nextTotal);
        return movementRepository.save(movement);
    }

    private void validateMovementRequest(StockMovementCreateRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos del movimiento son obligatorios");
        }
        String type = request.movementType();
        if (!STOCK_ENTRY.equals(type) && !CONSUMPTION.equals(type) && !TO_LAUNDRY.equals(type)
                && !FROM_LAUNDRY.equals(type) && !DISPOSAL.equals(type)
                && !"DELIVERY_TO_CABIN".equals(type)
                && !"COLLECTION_TO_LAUNDRY".equals(type)
                && !"COLLECTION_TO_DISPOSAL".equals(type)) {
            throw new IllegalArgumentException("Tipo de movimiento no permitido");
        }
        if (request.quantity() == null || request.quantity() <= 0) {
            throw new IllegalArgumentException("La cantidad del movimiento debe ser positiva");
        }
        requiredKey(request.idempotencyKey());
        if (DISPOSAL.equals(type)) {
            if (!WAREHOUSE.equals(request.sourceState()) && !LAUNDRY.equals(request.sourceState())) {
                throw new IllegalArgumentException("Indica si las unidades proceden del almacén o lavandería");
            }
            requiredText(request.reason(), "Indica el motivo del desecho");
        } else if (CONSUMPTION.equals(type)) {
            if (request.serviceRequestId() == null) {
                throw new IllegalArgumentException("El consumo debe asociarse a una solicitud de servicio");
            }
            if (request.sourceState() != null || request.reason() != null) {
                throw new IllegalArgumentException("El consumo no admite procedencia ni motivo");
            }
        } else if (!"DELIVERY_TO_CABIN".equals(type)
                && !"COLLECTION_TO_LAUNDRY".equals(type)
                && !"COLLECTION_TO_DISPOSAL".equals(type)
                && (request.sourceState() != null || request.reason() != null)) {
            throw new IllegalArgumentException("El motivo y el estado de origen solo aplican al desecho");
        }
    }

    private void validateTaskFulfillmentMovement(
            ServiceRequestEntity serviceRequest,
            StockEntity product,
            StockMovementCreateRequestDto movement) {
        if (serviceRequest == null) {
            return;
        }
        boolean consumableFulfillment = CONSUMPTION.equals(movement.movementType())
                || (DISPOSAL.equals(movement.movementType())
                && CONSUMABLE.equals(product.getStockType()));
        if (!consumableFulfillment) {
            return;
        }
        if (product.getSubcategory() == null
                || !Objects.equals(
                        product.getSubcategory().getSubcategoryId(),
                        serviceRequest.getSubcategory().getSubcategoryId())) {
            throw new RequestConflictException(
                    "El producto consumible no corresponde a la subcategoría de la solicitud");
        }
        Integer requestedQuantity = serviceRequest.getQuantity();
        if (requestedQuantity != null) {
            long alreadyProcessed = findTaskFulfillmentQuantity(
                    serviceRequest.getServiceRequestId(), product.getProductId());
            if (alreadyProcessed + movement.quantity() > requestedQuantity) {
                throw new RequestConflictException(
                        "El consumo y desecho no pueden superar la cantidad solicitada");
            }
        }
    }

    private long findTaskFulfillmentQuantity(Long serviceRequestId, Long productId) {
        return movementRepository.findAllByServiceRequestServiceRequestId(serviceRequestId).stream()
                .filter(movement -> Objects.equals(movement.getProduct().getProductId(), productId))
                .filter(movement -> CONSUMPTION.equals(movement.getMovementType())
                        || DISPOSAL.equals(movement.getMovementType()))
                .mapToLong(StockMovementEntity::getQuantity)
                .sum();
    }

    private void validateDuplicateAttempt(
            StockMovementEntity previous,
            Long productId,
            StockMovementCreateRequestDto request) {
        boolean matches = Objects.equals(previous.getProduct().getProductId(), productId)
                && Objects.equals(previous.getMovementType(), request.movementType())
                && Objects.equals(previous.getQuantity(), request.quantity())
                && Objects.equals(previous.getSourceState(), request.sourceState())
                && Objects.equals(previous.getReason(), request.reason())
                && Objects.equals(
                        previous.getServiceRequest() == null ? null : previous.getServiceRequest().getServiceRequestId(),
                        request.serviceRequestId());
        if (!matches) {
            throw new RequestConflictException("La clave de idempotencia ya se utilizó para otro movimiento");
        }
    }

    private ServiceRequestEntity validateWorkerTask(Long serviceRequestId, WorkerEntity worker) {
        if (worker == null) {
            throw new WorkerNotFoundException("desconocido");
        }
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(serviceRequestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(serviceRequestId));
        if (!"IN_PROGRESS".equals(request.getStatus())
                || request.getWorker() == null
                || !Objects.equals(request.getWorker().getWorkerId(), worker.getWorkerId())) {
            throw new RequestConflictException(
                    "La operación solo puede registrarse en una tarea en curso asignada a este trabajador");
        }
        String categoryType = request.getCategory().getType();
        if (!"SERVICE".equals(categoryType)
                && !("INCIDENT".equals(categoryType) && "Limpieza".equals(request.getCategory().getName()))) {
            throw new RequestConflictException("La operación de inventario solo está disponible en Housekeeping");
        }
        return request;
    }

    private WorkerEntity findWorker(String username) {
        return workerRepository.findByUserUsername(username).orElse(null);
    }

    private WorkerEntity findWorker(Long workerId) {
        if (workerId == null || workerId <= 0) {
            throw new IllegalArgumentException("Selecciona un trabajador válido");
        }
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId.toString()));
        boolean workerRole = worker.getUser().getRoles().stream()
                .anyMatch(role -> "ROLE_WORKER".equals(role.getName()));
        if (!workerRole) {
            throw new WorkerNotFoundException(workerId.toString());
        }
        return worker;
    }

    private void publishStockUpdate(Long productId) {
        eventPublisher.publishEvent(new StockUpdatedEvent(productId));
    }

    private void requireReusable(StockEntity product) {
        if (!REUSABLE.equals(product.getStockType())) {
            throw new RequestConflictException("Esta operación solo está disponible para productos reutilizables");
        }
    }

    private void requireAvailable(StockEntity product, int available, int requested) {
        if (available < requested) {
            throw new StockInsufficientException(product.getName(), available, requested);
        }
    }

    private int addUnits(int current, int addition) {
        if (addition > Integer.MAX_VALUE - current) {
            throw new IllegalArgumentException("La cantidad supera el límite de inventario permitido");
        }
        return current + addition;
    }

    private int requireNonNegative(Integer value, String message) {
        if (value == null || value < 0) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    private String normalizeProductType(String type) {
        if (!CONSUMABLE.equals(type) && !REUSABLE.equals(type)) {
            throw new IllegalArgumentException("El tipo de producto debe ser CONSUMABLE o REUSABLE");
        }
        return type;
    }

    private String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        String normalized = value.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("El nombre del producto no puede superar 160 caracteres");
        }
        return normalized;
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String normalized = description.trim();
        if (normalized.length() > 255) {
            throw new IllegalArgumentException("La descripción no puede superar 255 caracteres");
        }
        return normalized;
    }

    private String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private String requiredKey(String key) {
        if (key == null || key.isBlank() || key.length() > 160) {
            throw new IllegalArgumentException("La clave de idempotencia es obligatoria y no puede superar 160 caracteres");
        }
        return key;
    }

    private void validateActor(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("No se ha podido identificar al usuario autenticado");
        }
    }
}
